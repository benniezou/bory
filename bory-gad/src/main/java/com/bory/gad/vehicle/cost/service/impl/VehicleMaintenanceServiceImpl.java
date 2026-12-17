package com.bory.gad.vehicle.cost.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.cost.constants.VehicleMaintenanceConstants;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenance;
import com.bory.gad.vehicle.cost.domain.VehicleMaintenanceLine;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceActionRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceFinishRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceLineInput;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceLineRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceQuery;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceStartRequest;
import com.bory.gad.vehicle.cost.dto.VehicleMaintenanceUpsertRequest;
import com.bory.gad.vehicle.cost.service.IVehicleMaintenanceService;
import com.bory.gad.vehicle.cost.vo.VehicleMaintenanceDetailVO;
import com.bory.gad.vehicle.cost.vo.VehicleMaintenanceLineVO;
import com.bory.gad.vehicle.cost.vo.VehicleMaintenanceVO;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 车辆维修保养单编排（gad_vehicle_maintenance / gad_vehicle_maintenance_line）。
 *
 * <p>状态流转：REGISTERED → CONFIRMED → IN_PROGRESS → WAITING_ACCEPTANCE → COMPLETED，
 * REGISTERED/CONFIRMED/IN_PROGRESS 可取消（CANCELLED）；明细仅在 REGISTERED/CONFIRMED 可全量替换，
 * 验收人必须与制单人分离。
 */
@Service
public class VehicleMaintenanceServiceImpl implements IVehicleMaintenanceService {

    private static final String BIZ = VehicleMaintenanceTxService.BIZ;

    private static final int REASON_MAX_LENGTH = 500;

    private final VehicleMaintenanceTxService txService;

    private final VehicleMapper vehicleMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IVehicleHistoryService historyService;

    public VehicleMaintenanceServiceImpl(VehicleMaintenanceTxService txService,
                                         VehicleMapper vehicleMapper,
                                         IdempotencyGuard idempotencyGuard,
                                         CompanyScopeResolver companyScopeResolver,
                                         BusinessNumberGenerator numberGenerator,
                                         IVehicleHistoryService historyService) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleMaintenanceVO> page(VehicleMaintenanceQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleMaintenance> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleMaintenance>lambdaQuery()
                .eq(VehicleMaintenance::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleMaintenance::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleMaintenance::getVehicleId, query.getVehicleId())
                .eq(StringUtils.hasText(query.getMaintenanceType()), VehicleMaintenance::getMaintenanceType,
                        upperOrNull(query.getMaintenanceType()))
                .eq(StringUtils.hasText(query.getMaintenanceSource()), VehicleMaintenance::getMaintenanceSource,
                        upperOrNull(query.getMaintenanceSource()))
                .eq(StringUtils.hasText(query.getMaintenanceStatus()), VehicleMaintenance::getMaintenanceStatus,
                        upperOrNull(query.getMaintenanceStatus()))
                .ge(query.getDateFrom() != null, VehicleMaintenance::getCreatedAt, query.getDateFrom())
                .le(query.getDateTo() != null, VehicleMaintenance::getCreatedAt, query.getDateTo())
                .orderByDesc(VehicleMaintenance::getCreatedAt)
                .orderByDesc(VehicleMaintenance::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleMaintenance::getMaintenanceNo, kw).or()
                    .like(VehicleMaintenance::getMaintenanceTitle, kw));
        }
        IPage<VehicleMaintenance> source = txService.selectPage(page, wrapper);
        Page<VehicleMaintenanceVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleMaintenanceDetailVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        VehicleMaintenance record = requireMaintenance(company, id);
        List<VehicleMaintenanceLine> lines = txService.listLines(record.getId());
        VehicleMaintenanceDetailVO vo = new VehicleMaintenanceDetailVO();
        fillVO(vo, record);
        vo.setLines(lines.stream().map(this::toLineVO).collect(Collectors.toList()));
        return vo;
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleMaintenanceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleMaintenanceConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleMaintenance record = new VehicleMaintenance();
        record.setCompanyId(companyId);
        applyFields(companyId, record, request);
        record.setMaintenanceStatus(VehicleMaintenanceConstants.STATUS_REGISTERED);
        record.setCreatedBy(operator.getOperatorId());
        record.setMaintenanceNo(numberGenerator.next(VehicleMaintenanceConstants.NUMBER_MAINTENANCE, null));
        Long id = txService.create(record, operator, key, fingerprint);
        historyService.record(companyId, VehicleMaintenanceConstants.HISTORY_BUSINESS_TYPE, id,
                VehicleHistoryConstants.CHANGE_CREATE, null,
                VehicleHistorySnapshots.snapshot(id, record.getMaintenanceNo(),
                        VehicleMaintenanceConstants.STATUS_REGISTERED),
                null, operator.getOperatorId());
        return String.valueOf(id);
    }

    @Override
    public void update(VehicleMaintenanceUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少维修保养单ID");
        }
        String fingerprint = upsertFingerprint(VehicleMaintenanceConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, request.getId());
        if (!VehicleMaintenanceConstants.EDITABLE_STATUSES.contains(current.getMaintenanceStatus())) {
            throw new ServiceException("仅已登记或已确认的维修保养单可修改，当前状态：" + current.getMaintenanceStatus());
        }
        VehicleMaintenance patch = new VehicleMaintenance();
        patch.setId(current.getId());
        applyFields(companyId, patch, request);
        txService.updateEditable(companyId, current, patch, operator, key, fingerprint);
    }

    @Override
    public void replaceLines(Long companyIdRaw, Long id, VehicleMaintenanceLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = linesFingerprint(companyId, maintenanceId, request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, maintenanceId);
        if (!VehicleMaintenanceConstants.LINE_EDITABLE_STATUSES.contains(current.getMaintenanceStatus())) {
            throw new ServiceException("仅已登记或已确认的维修保养单可维护明细，当前状态："
                    + current.getMaintenanceStatus());
        }
        List<VehicleMaintenanceLineInput> inputs = request.getLines() == null
                ? Collections.<VehicleMaintenanceLineInput>emptyList() : request.getLines();
        List<VehicleMaintenanceLine> lines = new ArrayList<>();
        Set<Integer> lineNos = new HashSet<>();
        BigDecimal sum = BigDecimal.ZERO;
        boolean anyAmount = false;
        for (int i = 0; i < inputs.size(); i++) {
            VehicleMaintenanceLineInput input = inputs.get(i);
            if (input == null) {
                throw new ServiceException("维修明细行不能为空");
            }
            Integer lineNo = input.getLineNo();
            if (lineNo == null || lineNo <= 0) {
                throw new ServiceException("明细行号必须大于 0");
            }
            if (!lineNos.add(lineNo)) {
                throw new ServiceException("明细行号重复：" + lineNo);
            }
            VehicleMaintenanceLine line = new VehicleMaintenanceLine();
            line.setLineNo(lineNo);
            line.setItemType(normalizeItemType(input.getItemType()));
            line.setItemName(ValueFormats.requireText(input.getItemName(), "明细项目名称", 128));
            line.setItemDescription(ValueFormats.trimToNull(input.getItemDescription(), 1000, "明细项目说明"));
            BigDecimal quantity = ValueFormats.requirePositive(input.getQuantity(), "明细数量");
            line.setQuantity(quantity);
            line.setUnitCode(ValueFormats.trimToNull(input.getUnitCode(), 16, "明细单位"));
            BigDecimal unitPrice = input.getUnitPrice();
            if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("明细单价不能为负数");
            }
            line.setUnitPrice(unitPrice);
            BigDecimal lineAmount;
            if (unitPrice != null) {
                lineAmount = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
            } else {
                lineAmount = input.getLineAmount();
                if (lineAmount != null && lineAmount.compareTo(BigDecimal.ZERO) < 0) {
                    throw new ServiceException("明细金额不能为负数");
                }
            }
            line.setLineAmount(lineAmount);
            if (lineAmount != null) {
                sum = sum.add(lineAmount);
                anyAmount = true;
            }
            line.setResultDescription(ValueFormats.trimToNull(input.getResultDescription(), 1000, "处理结果"));
            lines.add(line);
        }
        BigDecimal amount;
        if (lines.isEmpty()) {
            amount = current.getMaintenanceAmount();
        } else {
            amount = anyAmount ? sum.setScale(2, RoundingMode.HALF_UP) : null;
        }
        txService.replaceLines(companyId, current, lines, amount, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMaintenanceConstants.ACTION_CONFIRM,
                str(companyId), str(maintenanceId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, maintenanceId);
        if (!VehicleMaintenanceConstants.STATUS_REGISTERED.equals(current.getMaintenanceStatus())) {
            throw new ServiceException("仅已登记的维修保养单可确认，当前状态：" + current.getMaintenanceStatus());
        }
        VehicleMaintenance patch = new VehicleMaintenance();
        patch.setMaintenanceStatus(VehicleMaintenanceConstants.STATUS_CONFIRMED);
        txService.transition(companyId, maintenanceId, VehicleMaintenanceConstants.STATUS_REGISTERED, patch,
                VehicleMaintenanceConstants.ACTION_CONFIRM, null, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleMaintenanceConstants.STATUS_REGISTERED,
                VehicleMaintenanceConstants.STATUS_CONFIRMED, null, operator);
    }

    @Override
    public void start(Long companyIdRaw, Long id, VehicleMaintenanceStartRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        LocalDateTime requestedStartAt = request == null ? null : request.getActualStartAt();
        String rawReason = request == null ? null : request.getReason();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMaintenanceConstants.ACTION_START,
                str(companyId), str(maintenanceId), str(requestedStartAt), trim(rawReason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, maintenanceId);
        if (!VehicleMaintenanceConstants.STATUS_CONFIRMED.equals(current.getMaintenanceStatus())) {
            throw new ServiceException("仅已确认的维修保养单可开始维修，当前状态：" + current.getMaintenanceStatus());
        }
        LocalDateTime startAt = requestedStartAt == null ? LocalDateTime.now() : requestedStartAt;
        if (current.getActualEndAt() != null && startAt.isAfter(current.getActualEndAt())) {
            throw new ServiceException("实际开始时间不能晚于实际完成时间");
        }
        String reason = truncateReason(rawReason);
        VehicleMaintenance patch = new VehicleMaintenance();
        patch.setMaintenanceStatus(VehicleMaintenanceConstants.STATUS_IN_PROGRESS);
        patch.setActualStartAt(startAt);
        txService.transition(companyId, maintenanceId, VehicleMaintenanceConstants.STATUS_CONFIRMED, patch,
                VehicleMaintenanceConstants.ACTION_START, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleMaintenanceConstants.STATUS_CONFIRMED,
                VehicleMaintenanceConstants.STATUS_IN_PROGRESS, reason, operator);
    }

    @Override
    public void finish(Long companyIdRaw, Long id, VehicleMaintenanceFinishRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        LocalDateTime requestedEndAt = request == null ? null : request.getActualEndAt();
        String rawReason = request == null ? null : request.getReason();
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMaintenanceConstants.ACTION_FINISH,
                str(companyId), str(maintenanceId), str(requestedEndAt), trim(rawReason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, maintenanceId);
        if (!VehicleMaintenanceConstants.STATUS_IN_PROGRESS.equals(current.getMaintenanceStatus())) {
            throw new ServiceException("仅维修中的维修保养单可完工，当前状态：" + current.getMaintenanceStatus());
        }
        LocalDateTime endAt = requestedEndAt == null ? LocalDateTime.now() : requestedEndAt;
        if (current.getActualStartAt() != null && endAt.isBefore(current.getActualStartAt())) {
            throw new ServiceException("实际完成时间不能早于实际开始时间");
        }
        String reason = truncateReason(rawReason);
        VehicleMaintenance patch = new VehicleMaintenance();
        patch.setMaintenanceStatus(VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE);
        patch.setActualEndAt(endAt);
        txService.transition(companyId, maintenanceId, VehicleMaintenanceConstants.STATUS_IN_PROGRESS, patch,
                VehicleMaintenanceConstants.ACTION_FINISH, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleMaintenanceConstants.STATUS_IN_PROGRESS,
                VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE, reason, operator);
    }

    @Override
    public void accept(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMaintenanceConstants.ACTION_ACCEPT,
                str(companyId), str(maintenanceId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, maintenanceId);
        if (!VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE.equals(current.getMaintenanceStatus())) {
            throw new ServiceException("仅待验收的维修保养单可验收，当前状态：" + current.getMaintenanceStatus());
        }
        if (current.getCreatedBy() != null && current.getCreatedBy().equals(operator.getOperatorId())) {
            throw new ServiceException("验收人不能与制单人相同");
        }
        VehicleMaintenance patch = new VehicleMaintenance();
        patch.setMaintenanceStatus(VehicleMaintenanceConstants.STATUS_COMPLETED);
        patch.setAcceptedBy(operator.getOperatorId());
        patch.setAcceptedAt(LocalDateTime.now());
        txService.transition(companyId, maintenanceId, VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE,
                patch, VehicleMaintenanceConstants.ACTION_ACCEPT, null, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleMaintenanceConstants.STATUS_WAITING_ACCEPTANCE,
                VehicleMaintenanceConstants.STATUS_COMPLETED, null, operator);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, VehicleMaintenanceActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleMaintenanceConstants.ACTION_CANCEL,
                str(companyId), str(maintenanceId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleMaintenance current = requireMaintenance(companyId, maintenanceId);
        if (!VehicleMaintenanceConstants.CANCELLABLE_STATUSES.contains(current.getMaintenanceStatus())) {
            throw new ServiceException("当前状态不可取消：" + current.getMaintenanceStatus());
        }
        String fromStatus = current.getMaintenanceStatus();
        VehicleMaintenance patch = new VehicleMaintenance();
        patch.setMaintenanceStatus(VehicleMaintenanceConstants.STATUS_CANCELLED);
        txService.transition(companyId, maintenanceId, fromStatus, patch,
                VehicleMaintenanceConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
        recordHistory(companyId, current, fromStatus, VehicleMaintenanceConstants.STATUS_CANCELLED, reason,
                operator);
    }

    // ------------------------------------------------------------ 内部方法

    private void applyFields(Long companyId, VehicleMaintenance target, VehicleMaintenanceUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        target.setMaintenanceType(normalizeMaintenanceType(request.getMaintenanceType()));
        target.setMaintenanceSource(normalizeMaintenanceSource(request.getMaintenanceSource()));
        Long sourceRecordId = request.getSourceRecordId();
        if (sourceRecordId != null && sourceRecordId <= 0L) {
            throw new ServiceException("来源记录ID不正确");
        }
        target.setSourceRecordId(sourceRecordId);
        target.setMaintenanceTitle(ValueFormats.requireText(request.getMaintenanceTitle(), "维修保养主题", 128));
        target.setProblemDescription(ValueFormats.trimToNull(request.getProblemDescription(), 2000, "故障/维护说明"));
        Long vendorId = request.getMaintenanceVendorId();
        if (vendorId != null && vendorId <= 0L) {
            throw new ServiceException("维修服务商ID不正确");
        }
        target.setMaintenanceVendorId(vendorId);
        target.setMaintenanceVendorName(ValueFormats.trimToNull(request.getMaintenanceVendorName(), 128, "维修服务商名称"));
        LocalDateTime actualStartAt = request.getActualStartAt();
        LocalDateTime actualEndAt = request.getActualEndAt();
        if (actualEndAt != null && actualStartAt != null && actualEndAt.isBefore(actualStartAt)) {
            throw new ServiceException("实际完成时间不能早于实际开始时间");
        }
        target.setPlannedStartAt(request.getPlannedStartAt());
        target.setActualStartAt(actualStartAt);
        target.setActualEndAt(actualEndAt);
        if (request.getMileageReading() != null && request.getMileageReading().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("维修时里程不能为负数");
        }
        target.setMileageReading(request.getMileageReading());
        if (request.getOperatingHours() != null && request.getOperatingHours().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("维修时运行小时不能为负数");
        }
        target.setOperatingHours(request.getOperatingHours());
        if (request.getMaintenanceAmount() != null
                && request.getMaintenanceAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("维修保养金额不能为负数");
        }
        target.setMaintenanceAmount(request.getMaintenanceAmount());
        target.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种"));
        target.setVehicleUnavailable(normalizeVehicleUnavailable(request.getVehicleUnavailable()));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 2000, "备注"));
    }

    private VehicleMaintenance requireMaintenance(Long companyId, Long id) {
        Long maintenanceId = ValueFormats.requireId(id, "维修保养单ID");
        VehicleMaintenance record = txService.selectInCompany(companyId, maintenanceId);
        if (record == null) {
            throw new ServiceException("维修保养单不存在或无权访问");
        }
        return record;
    }

    private Vehicle requireUsableVehicle(Long companyId, Long vehicleId) {
        Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null || (vehicle.getDelFlag() != null && !"0".equals(vehicle.getDelFlag()))) {
            throw new ServiceException("车辆不存在或已删除");
        }
        if (!companyId.equals(vehicle.getCompanyId())) {
            throw new ServiceException("车辆不存在或无权访问");
        }
        if (VehicleConstants.STATUS_SCRAPPED.equals(vehicle.getVehicleStatus())) {
            throw new ServiceException("车辆已报废，不能登记维修保养单");
        }
        return vehicle;
    }

    private void recordHistory(Long companyId, VehicleMaintenance current, String fromStatus, String toStatus,
                               String reason, OperatorContext operator) {
        historyService.record(companyId, VehicleMaintenanceConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getMaintenanceNo(), fromStatus),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getMaintenanceNo(), toStatus),
                reason, operator.getOperatorId());
    }

    private static String normalizeMaintenanceType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("维修类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleMaintenanceConstants.MAINTENANCE_TYPES.contains(normalized)) {
            throw new ServiceException("维修类型不正确，仅支持 REPAIR/PREVENTIVE/EMERGENCY/OVERHAUL/OTHER");
        }
        return normalized;
    }

    private static String normalizeMaintenanceSource(String value) {
        if (!StringUtils.hasText(value)) {
            return VehicleMaintenanceConstants.SOURCE_MANUAL;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleMaintenanceConstants.MAINTENANCE_SOURCES.contains(normalized)) {
            throw new ServiceException("维修来源不正确，仅支持 MANUAL/CHECK/FAULT/PLAN");
        }
        return normalized;
    }

    private static String normalizeItemType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("明细项目类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleMaintenanceConstants.LINE_ITEM_TYPES.contains(normalized)) {
            throw new ServiceException("明细项目类型不正确，仅支持 REPAIR/PART/LABOR/INSPECTION/OTHER");
        }
        return normalized;
    }

    private static int normalizeVehicleUnavailable(Integer value) {
        if (value == null) {
            return 1;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException("维修期间是否停用车辆只能为 0 或 1");
        }
        return value;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleMaintenanceUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), trim(request.getMaintenanceType()),
                trim(request.getMaintenanceSource()), str(request.getSourceRecordId()),
                trim(request.getMaintenanceTitle()), trim(request.getProblemDescription()),
                str(request.getMaintenanceVendorId()), trim(request.getMaintenanceVendorName()),
                str(request.getPlannedStartAt()), str(request.getActualStartAt()), str(request.getActualEndAt()),
                str(request.getMileageReading()), str(request.getOperatingHours()),
                str(request.getMaintenanceAmount()), trim(request.getCurrencyCode()),
                str(request.getVehicleUnavailable()), trim(request.getRemark())));
    }

    private String linesFingerprint(Long companyId, Long maintenanceId, VehicleMaintenanceLineRequest request) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(VehicleMaintenanceConstants.ACTION_LINE_UPDATE);
        parts.add(str(companyId));
        parts.add(str(maintenanceId));
        List<VehicleMaintenanceLineInput> inputs = request.getLines() == null
                ? Collections.<VehicleMaintenanceLineInput>emptyList() : request.getLines();
        parts.add(String.valueOf(inputs.size()));
        for (VehicleMaintenanceLineInput input : inputs) {
            if (input == null) {
                parts.add("");
                continue;
            }
            parts.add(str(input.getLineNo()));
            parts.add(trim(input.getItemType()));
            parts.add(trim(input.getItemName()));
            parts.add(trim(input.getItemDescription()));
            parts.add(str(input.getQuantity()));
            parts.add(trim(input.getUnitCode()));
            parts.add(str(input.getUnitPrice()));
            parts.add(str(input.getLineAmount()));
            parts.add(trim(input.getResultDescription()));
        }
        return RequestFingerprint.of(parts);
    }

    private void fillVO(VehicleMaintenanceVO vo, VehicleMaintenance record) {
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setMaintenanceNo(record.getMaintenanceNo());
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setMaintenanceType(record.getMaintenanceType());
        vo.setMaintenanceSource(record.getMaintenanceSource());
        vo.setSourceRecordId(ValueFormats.id(record.getSourceRecordId()));
        vo.setMaintenanceTitle(record.getMaintenanceTitle());
        vo.setProblemDescription(record.getProblemDescription());
        vo.setMaintenanceVendorId(ValueFormats.id(record.getMaintenanceVendorId()));
        vo.setMaintenanceVendorName(record.getMaintenanceVendorName());
        vo.setPlannedStartAt(ValueFormats.dateTime(record.getPlannedStartAt()));
        vo.setActualStartAt(ValueFormats.dateTime(record.getActualStartAt()));
        vo.setActualEndAt(ValueFormats.dateTime(record.getActualEndAt()));
        vo.setMileageReading(ValueFormats.decimal(record.getMileageReading()));
        vo.setOperatingHours(ValueFormats.decimal(record.getOperatingHours()));
        vo.setMaintenanceAmount(ValueFormats.decimal(record.getMaintenanceAmount()));
        vo.setCurrencyCode(record.getCurrencyCode());
        vo.setMaintenanceStatus(record.getMaintenanceStatus());
        vo.setVehicleUnavailable(record.getVehicleUnavailable());
        vo.setAcceptedBy(ValueFormats.id(record.getAcceptedBy()));
        vo.setAcceptedAt(ValueFormats.dateTime(record.getAcceptedAt()));
        vo.setRemark(record.getRemark());
        vo.setCreatedBy(ValueFormats.id(record.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(record.getUpdatedAt()));
    }

    private VehicleMaintenanceVO toVO(VehicleMaintenance record) {
        VehicleMaintenanceVO vo = new VehicleMaintenanceVO();
        fillVO(vo, record);
        return vo;
    }

    private VehicleMaintenanceLineVO toLineVO(VehicleMaintenanceLine line) {
        VehicleMaintenanceLineVO vo = new VehicleMaintenanceLineVO();
        vo.setId(ValueFormats.id(line.getId()));
        vo.setMaintenanceId(ValueFormats.id(line.getMaintenanceId()));
        vo.setLineNo(line.getLineNo());
        vo.setItemType(line.getItemType());
        vo.setItemName(line.getItemName());
        vo.setItemDescription(line.getItemDescription());
        vo.setQuantity(ValueFormats.decimal(line.getQuantity()));
        vo.setUnitCode(line.getUnitCode());
        vo.setUnitPrice(ValueFormats.decimal(line.getUnitPrice()));
        vo.setLineAmount(ValueFormats.decimal(line.getLineAmount()));
        vo.setResultDescription(line.getResultDescription());
        vo.setCreatedAt(ValueFormats.dateTime(line.getCreatedAt()));
        return vo;
    }

    private static String actionReason(VehicleMaintenanceActionRequest request) {
        if (request == null) {
            return null;
        }
        if (StringUtils.hasText(request.getReason())) {
            return request.getReason().trim();
        }
        if (StringUtils.hasText(request.getComment())) {
            return request.getComment().trim();
        }
        if (StringUtils.hasText(request.getRemark())) {
            return request.getRemark().trim();
        }
        return null;
    }

    private static String truncateReason(String value) {
        if (value == null || value.length() <= REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, REASON_MAX_LENGTH);
    }

    private static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    private static String upperOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
