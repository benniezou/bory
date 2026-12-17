package com.bory.gad.vehicle.safety.service.impl;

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
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.history.constants.VehicleHistoryConstants;
import com.bory.gad.vehicle.history.constants.VehicleHistorySnapshots;
import com.bory.gad.vehicle.history.service.IVehicleHistoryService;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.safety.constants.VehicleViolationConstants;
import com.bory.gad.vehicle.safety.domain.VehicleViolation;
import com.bory.gad.vehicle.safety.dto.VehicleViolationActionRequest;
import com.bory.gad.vehicle.safety.dto.VehicleViolationQuery;
import com.bory.gad.vehicle.safety.dto.VehicleViolationUpsertRequest;
import com.bory.gad.vehicle.safety.service.IVehicleViolationService;
import com.bory.gad.vehicle.safety.vo.VehicleViolationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 车辆违章记录编排（gad_vehicle_violation）。
 *
 * <p>状态流转：UNPROCESSED → PROCESSING → COMPLETED；UNPROCESSED/PROCESSING → DISPUTED；
 * UNPROCESSED/PROCESSING/DISPUTED → CANCELLED；COMPLETED/CANCELLED 不可再改。
 */
@Service
public class VehicleViolationServiceImpl implements IVehicleViolationService {

    private static final String BIZ = VehicleViolationTxService.BIZ;

    private static final int REASON_MAX_LENGTH = 500;

    private final VehicleViolationTxService txService;

    private final VehicleMapper vehicleMapper;

    private final VehicleDriverMapper vehicleDriverMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    private final IVehicleHistoryService historyService;

    public VehicleViolationServiceImpl(VehicleViolationTxService txService,
                                       VehicleMapper vehicleMapper,
                                       VehicleDriverMapper vehicleDriverMapper,
                                       IdempotencyGuard idempotencyGuard,
                                       CompanyScopeResolver companyScopeResolver,
                                       BusinessNumberGenerator numberGenerator,
                                       IVehicleHistoryService historyService) {
        this.txService = txService;
        this.vehicleMapper = vehicleMapper;
        this.vehicleDriverMapper = vehicleDriverMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
        this.historyService = historyService;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleViolationVO> page(VehicleViolationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleViolation> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleViolation>lambdaQuery()
                .eq(VehicleViolation::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleViolation::getSiteId, query.getSiteId())
                .eq(query.getVehicleId() != null, VehicleViolation::getVehicleId, query.getVehicleId())
                .eq(query.getDriverId() != null, VehicleViolation::getDriverId, query.getDriverId())
                .eq(StringUtils.hasText(query.getHandlingStatus()), VehicleViolation::getHandlingStatus,
                        upperOrNull(query.getHandlingStatus()))
                .eq(StringUtils.hasText(query.getResponsibilityType()), VehicleViolation::getResponsibilityType,
                        upperOrNull(query.getResponsibilityType()))
                .orderByDesc(VehicleViolation::getViolationAt)
                .orderByDesc(VehicleViolation::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleViolation::getViolationNo, kw).or()
                    .like(VehicleViolation::getViolationType, kw).or()
                    .like(VehicleViolation::getViolationLocation, kw));
        }
        IPage<VehicleViolation> source = txService.selectPage(page, wrapper);
        Page<VehicleViolationVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleViolationVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireViolation(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleViolationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleViolationConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleViolation record = new VehicleViolation();
        record.setCompanyId(companyId);
        applyFields(companyId, record, request);
        record.setHandlingStatus(VehicleViolationConstants.STATUS_UNPROCESSED);
        record.setCreatedBy(operator.getOperatorId());
        record.setViolationNo(numberGenerator.next(VehicleViolationConstants.NUMBER_VIOLATION, null));
        Long id = txService.create(record, operator, key, fingerprint);
        historyService.record(companyId, VehicleViolationConstants.HISTORY_BUSINESS_TYPE, id,
                VehicleHistoryConstants.CHANGE_CREATE, null,
                VehicleHistorySnapshots.snapshot(id, record.getViolationNo(),
                        VehicleViolationConstants.STATUS_UNPROCESSED),
                null, operator.getOperatorId());
        return String.valueOf(id);
    }

    @Override
    public void update(VehicleViolationUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少违章记录ID");
        }
        String fingerprint = upsertFingerprint(VehicleViolationConstants.ACTION_UPDATE, companyId, request.getId(),
                request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleViolation current = requireViolation(companyId, request.getId());
        if (!VehicleViolationConstants.EDITABLE_STATUSES.contains(current.getHandlingStatus())) {
            throw new ServiceException("仅未处理或申诉中的违章记录可修改，当前状态：" + current.getHandlingStatus());
        }
        VehicleViolation patch = new VehicleViolation();
        patch.setId(current.getId());
        applyFields(companyId, patch, request);
        txService.updateEditable(companyId, current, patch, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void handle(Long companyIdRaw, Long id, VehicleViolationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long violationId = ValueFormats.requireId(id, "违章记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleViolationConstants.ACTION_HANDLE,
                str(companyId), str(violationId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleViolation current = requireViolation(companyId, violationId);
        if (!VehicleViolationConstants.HANDLE_FROM_STATUSES.contains(current.getHandlingStatus())) {
            throw new ServiceException("当前状态不可处理：" + current.getHandlingStatus());
        }
        String fromStatus = current.getHandlingStatus();
        VehicleViolation patch = new VehicleViolation();
        patch.setHandlingStatus(VehicleViolationConstants.STATUS_PROCESSING);
        txService.transition(companyId, violationId, fromStatus, patch,
                VehicleViolationConstants.ACTION_HANDLE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, fromStatus, VehicleViolationConstants.STATUS_PROCESSING, reason, operator);
    }

    @Override
    public void dispute(Long companyIdRaw, Long id, VehicleViolationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long violationId = ValueFormats.requireId(id, "违章记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleViolationConstants.ACTION_DISPUTE,
                str(companyId), str(violationId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleViolation current = requireViolation(companyId, violationId);
        if (!VehicleViolationConstants.DISPUTE_FROM_STATUSES.contains(current.getHandlingStatus())) {
            throw new ServiceException("当前状态不可申诉：" + current.getHandlingStatus());
        }
        String fromStatus = current.getHandlingStatus();
        VehicleViolation patch = new VehicleViolation();
        patch.setHandlingStatus(VehicleViolationConstants.STATUS_DISPUTED);
        txService.transition(companyId, violationId, fromStatus, patch,
                VehicleViolationConstants.ACTION_DISPUTE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, fromStatus, VehicleViolationConstants.STATUS_DISPUTED, reason, operator);
    }

    @Override
    public void complete(Long companyIdRaw, Long id, VehicleViolationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long violationId = ValueFormats.requireId(id, "违章记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleViolationConstants.ACTION_COMPLETE,
                str(companyId), str(violationId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleViolation current = requireViolation(companyId, violationId);
        if (!VehicleViolationConstants.STATUS_PROCESSING.equals(current.getHandlingStatus())) {
            throw new ServiceException("仅处理中的违章记录可完成，当前状态：" + current.getHandlingStatus());
        }
        VehicleViolation patch = new VehicleViolation();
        patch.setHandlingStatus(VehicleViolationConstants.STATUS_COMPLETED);
        patch.setHandledBy(operator.getOperatorId());
        patch.setHandledAt(LocalDateTime.now());
        txService.transition(companyId, violationId, VehicleViolationConstants.STATUS_PROCESSING, patch,
                VehicleViolationConstants.ACTION_COMPLETE, reason, operator, key, fingerprint);
        recordHistory(companyId, current, VehicleViolationConstants.STATUS_PROCESSING,
                VehicleViolationConstants.STATUS_COMPLETED, reason, operator);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, VehicleViolationActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long violationId = ValueFormats.requireId(id, "违章记录ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = truncateReason(actionReason(request));
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleViolationConstants.ACTION_CANCEL,
                str(companyId), str(violationId), trim(reason)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleViolation current = requireViolation(companyId, violationId);
        if (!VehicleViolationConstants.CANCELLABLE_STATUSES.contains(current.getHandlingStatus())) {
            throw new ServiceException("当前状态不可取消：" + current.getHandlingStatus());
        }
        String fromStatus = current.getHandlingStatus();
        VehicleViolation patch = new VehicleViolation();
        patch.setHandlingStatus(VehicleViolationConstants.STATUS_CANCELLED);
        txService.transition(companyId, violationId, fromStatus, patch,
                VehicleViolationConstants.ACTION_CANCEL, reason, operator, key, fingerprint);
        recordHistory(companyId, current, fromStatus, VehicleViolationConstants.STATUS_CANCELLED, reason, operator);
    }

    // ------------------------------------------------------------ 内部方法

    private void applyFields(Long companyId, VehicleViolation target, VehicleViolationUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        Long driverId = request.getDriverId();
        if (driverId != null) {
            if (driverId <= 0L) {
                throw new ServiceException("驾驶员档案ID不正确");
            }
            VehicleDriver driver = vehicleDriverMapper.selectById(driverId);
            if (driver == null || !companyId.equals(driver.getCompanyId())) {
                throw new ServiceException("驾驶员档案不存在或无权访问");
            }
        }
        target.setDriverId(driverId);
        target.setTripId(optionalId(request.getTripId(), "行程ID"));
        if (request.getViolationAt() == null) {
            throw new ServiceException("违章发生时间不能为空");
        }
        target.setViolationAt(request.getViolationAt());
        target.setViolationLocation(ValueFormats.trimToNull(request.getViolationLocation(), 500, "违章地点"));
        target.setViolationType(ValueFormats.requireText(request.getViolationType(), "违章类型", 64));
        target.setViolationDescription(ValueFormats.trimToNull(request.getViolationDescription(), 2000, "违章说明"));
        if (request.getPenaltyAmount() != null && request.getPenaltyAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("罚款金额不能为负数");
        }
        target.setPenaltyAmount(request.getPenaltyAmount());
        target.setCurrencyCode(ValueFormats.trimToNull(request.getCurrencyCode(), 8, "币种"));
        if (request.getPenaltyPoints() != null && request.getPenaltyPoints() < 0) {
            throw new ServiceException("扣分不能为负数");
        }
        target.setPenaltyPoints(request.getPenaltyPoints());
        target.setResponsibilityType(normalizeResponsibilityType(request.getResponsibilityType()));
        target.setExpenseId(optionalId(request.getExpenseId(), "关联车辆费用ID"));
        target.setFileRelationId(optionalId(request.getFileRelationId(), "违章凭证附件ID"));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    private VehicleViolation requireViolation(Long companyId, Long id) {
        Long violationId = ValueFormats.requireId(id, "违章记录ID");
        VehicleViolation record = txService.selectInCompany(companyId, violationId);
        if (record == null) {
            throw new ServiceException("违章记录不存在或无权访问");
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
            throw new ServiceException("车辆已报废，不能登记违章记录");
        }
        return vehicle;
    }

    private void recordHistory(Long companyId, VehicleViolation current, String fromStatus, String toStatus,
                               String reason, OperatorContext operator) {
        historyService.record(companyId, VehicleViolationConstants.HISTORY_BUSINESS_TYPE, current.getId(),
                VehicleHistoryConstants.CHANGE_STATUS_CHANGE,
                VehicleHistorySnapshots.snapshot(current.getId(), current.getViolationNo(), fromStatus),
                VehicleHistorySnapshots.snapshot(current.getId(), current.getViolationNo(), toStatus),
                reason, operator.getOperatorId());
    }

    private static String normalizeResponsibilityType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleViolationConstants.RESPONSIBILITY_TYPES.contains(normalized)) {
            throw new ServiceException("责任类型不正确，仅支持 DRIVER/COMPANY/SHARED/UNKNOWN");
        }
        return normalized;
    }

    private static Long optionalId(Long value, String fieldName) {
        if (value == null) {
            return null;
        }
        if (value <= 0L) {
            throw new ServiceException(fieldName + "不正确");
        }
        return value;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleViolationUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getVehicleId()), str(request.getDriverId()),
                str(request.getTripId()), str(request.getViolationAt()), trim(request.getViolationLocation()),
                trim(request.getViolationType()), trim(request.getViolationDescription()),
                str(request.getPenaltyAmount()), trim(request.getCurrencyCode()),
                str(request.getPenaltyPoints()), trim(request.getResponsibilityType()),
                str(request.getExpenseId()), str(request.getFileRelationId()), trim(request.getRemark())));
    }

    private VehicleViolationVO toVO(VehicleViolation record) {
        VehicleViolationVO vo = new VehicleViolationVO();
        vo.setId(ValueFormats.id(record.getId()));
        vo.setCompanyId(ValueFormats.id(record.getCompanyId()));
        vo.setSiteId(ValueFormats.id(record.getSiteId()));
        vo.setViolationNo(record.getViolationNo());
        vo.setVehicleId(ValueFormats.id(record.getVehicleId()));
        vo.setDriverId(ValueFormats.id(record.getDriverId()));
        vo.setTripId(ValueFormats.id(record.getTripId()));
        vo.setViolationAt(ValueFormats.dateTime(record.getViolationAt()));
        vo.setViolationLocation(record.getViolationLocation());
        vo.setViolationType(record.getViolationType());
        vo.setViolationDescription(record.getViolationDescription());
        vo.setPenaltyAmount(ValueFormats.decimal(record.getPenaltyAmount()));
        vo.setCurrencyCode(record.getCurrencyCode());
        vo.setPenaltyPoints(record.getPenaltyPoints());
        vo.setResponsibilityType(record.getResponsibilityType());
        vo.setHandlingStatus(record.getHandlingStatus());
        vo.setHandledBy(ValueFormats.id(record.getHandledBy()));
        vo.setHandledAt(ValueFormats.dateTime(record.getHandledAt()));
        vo.setExpenseId(ValueFormats.id(record.getExpenseId()));
        vo.setFileRelationId(ValueFormats.id(record.getFileRelationId()));
        vo.setRemark(record.getRemark());
        vo.setCreatedBy(ValueFormats.id(record.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(record.getCreatedAt()));
        return vo;
    }

    private static String actionReason(VehicleViolationActionRequest request) {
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
