package com.bory.gad.vehicle.operation.service.impl;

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
import com.bory.gad.vehicle.archive.constants.VehicleDriverConstants;
import com.bory.gad.vehicle.archive.domain.VehicleDriver;
import com.bory.gad.vehicle.archive.mapper.VehicleDriverMapper;
import com.bory.gad.vehicle.constants.VehicleConstants;
import com.bory.gad.vehicle.domain.Vehicle;
import com.bory.gad.vehicle.mapper.VehicleMapper;
import com.bory.gad.vehicle.operation.constants.VehicleDispatchConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.dto.VehicleActionRequest;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchQuery;
import com.bory.gad.vehicle.operation.dto.VehicleDispatchUpsertRequest;
import com.bory.gad.vehicle.operation.mapper.VehicleApplicationMapper;
import com.bory.gad.vehicle.operation.service.IVehicleDispatchService;
import com.bory.gad.vehicle.operation.vo.VehicleDispatchVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 车辆派车单编排（gad_vehicle_dispatch）。
 *
 * <p>状态流转：DRAFT → CONFIRMED（确认：校验计划时间完整、同车辆/驾驶员重叠时段防重、关联申请必须已审核通过；
 * 业务规则 09.5 #4）→ IN_PROGRESS（开始执行）→ RETURNED（登记归还）→ COMPLETED（完成，联动申请完成）；
 * DRAFT/CONFIRMED → CANCELLED（取消已确认派车联动释放关联申请）。仅 DRAFT 可修改。
 */
@Service
public class VehicleDispatchServiceImpl implements IVehicleDispatchService {

    private static final String BIZ = VehicleDispatchTxService.BIZ;

    private final VehicleDispatchTxService txService;

    private final VehicleApplicationMapper applicationMapper;

    private final VehicleMapper vehicleMapper;

    private final VehicleDriverMapper vehicleDriverMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    private final BusinessNumberGenerator numberGenerator;

    public VehicleDispatchServiceImpl(VehicleDispatchTxService txService,
                                      VehicleApplicationMapper applicationMapper,
                                      VehicleMapper vehicleMapper,
                                      VehicleDriverMapper vehicleDriverMapper,
                                      IdempotencyGuard idempotencyGuard,
                                      CompanyScopeResolver companyScopeResolver,
                                      BusinessNumberGenerator numberGenerator) {
        this.txService = txService;
        this.applicationMapper = applicationMapper;
        this.vehicleMapper = vehicleMapper;
        this.vehicleDriverMapper = vehicleDriverMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
        this.numberGenerator = numberGenerator;
    }

    // ------------------------------------------------------------ 查询

    @Override
    public IPage<VehicleDispatchVO> page(VehicleDispatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = requireCompany(query.getCompanyId());
        long pageNum = query.getPageNum() <= 0L ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() <= 0L ? 10L : Math.min(query.getPageSize(), 200L);
        Page<VehicleDispatch> page = new Page<>(pageNum, pageSize);
        var wrapper = Wrappers.<VehicleDispatch>lambdaQuery()
                .eq(VehicleDispatch::getCompanyId, companyId)
                .eq(query.getSiteId() != null, VehicleDispatch::getSiteId, query.getSiteId())
                .eq(query.getApplicationId() != null, VehicleDispatch::getApplicationId, query.getApplicationId())
                .eq(query.getVehicleId() != null, VehicleDispatch::getVehicleId, query.getVehicleId())
                .eq(query.getDriverId() != null, VehicleDispatch::getDriverId, query.getDriverId())
                .eq(StringUtils.hasText(query.getDispatchType()), VehicleDispatch::getDispatchType,
                        upperOrNull(query.getDispatchType()))
                .eq(StringUtils.hasText(query.getDispatchSource()), VehicleDispatch::getDispatchSource,
                        upperOrNull(query.getDispatchSource()))
                .eq(StringUtils.hasText(query.getDispatchStatus()), VehicleDispatch::getDispatchStatus,
                        upperOrNull(query.getDispatchStatus()))
                .orderByDesc(VehicleDispatch::getCreatedAt)
                .orderByDesc(VehicleDispatch::getId);
        if (StringUtils.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(VehicleDispatch::getDispatchNo, kw).or()
                    .like(VehicleDispatch::getDispatchPurpose, kw));
        }
        IPage<VehicleDispatch> source = txService.selectPage(page, wrapper);
        Page<VehicleDispatchVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public VehicleDispatchVO detail(Long companyId, Long id) {
        Long company = requireCompany(companyId);
        return toVO(requireDispatch(company, id));
    }

    // ------------------------------------------------------------ 维护

    @Override
    public String create(VehicleDispatchUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = upsertFingerprint(VehicleDispatchConstants.ACTION_CREATE, companyId, null, request);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        VehicleDispatch dispatch = new VehicleDispatch();
        dispatch.setCompanyId(companyId);
        applyDispatchFields(companyId, dispatch, request);
        dispatch.setDispatchStatus(VehicleDispatchConstants.STATUS_DRAFT);
        dispatch.setVersion(0);
        dispatch.setCreatedBy(operator.getOperatorId());
        dispatch.setDispatchNo(numberGenerator.next(VehicleDispatchConstants.NUMBER_DISPATCH, null));
        return String.valueOf(txService.create(dispatch, operator, key, fingerprint));
    }

    @Override
    public void update(VehicleDispatchUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        if (request.getId() == null) {
            throw new ServiceException("缺少派车单ID");
        }
        String fingerprint = upsertFingerprint(VehicleDispatchConstants.ACTION_UPDATE, companyId,
                request.getId(), request);
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDispatch current = requireDispatch(companyId, request.getId());
        if (!VehicleDispatchConstants.STATUS_DRAFT.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅草稿状态的派车单可修改，当前状态：" + current.getDispatchStatus());
        }
        VehicleDispatch patch = new VehicleDispatch();
        patch.setId(current.getId());
        applyDispatchFields(companyId, patch, request);
        txService.updateDraft(companyId, current, patch, operator, key, fingerprint);
    }

    private void applyDispatchFields(Long companyId, VehicleDispatch target, VehicleDispatchUpsertRequest request) {
        target.setSiteId(ValueFormats.requireId(request.getSiteId(), "站点ID"));
        Long vehicleId = ValueFormats.requireId(request.getVehicleId(), "车辆ID");
        requireUsableVehicle(companyId, vehicleId);
        target.setVehicleId(vehicleId);
        if (request.getDriverId() != null) {
            requireActiveDriver(companyId, request.getDriverId());
            target.setDriverId(request.getDriverId());
        } else {
            target.setDriverId(null);
        }
        target.setDispatchType(normalizeDispatchType(request.getDispatchType()));
        target.setDispatchSource(normalizeDispatchSource(request.getDispatchSource()));
        LocalDate dispatchDate = request.getDispatchDate();
        if (dispatchDate == null) {
            throw new ServiceException("派车日期不能为空");
        }
        target.setDispatchDate(dispatchDate);
        LocalDateTime plannedDepartureAt = request.getPlannedDepartureAt();
        LocalDateTime plannedReturnAt = request.getPlannedReturnAt();
        if (plannedDepartureAt != null && plannedReturnAt != null && !plannedReturnAt.isAfter(plannedDepartureAt)) {
            throw new ServiceException("计划返回时间必须晚于计划出发时间");
        }
        target.setPlannedDepartureAt(plannedDepartureAt);
        target.setPlannedReturnAt(plannedReturnAt);
        if (request.getApplicationId() != null) {
            requireApplicationExists(companyId, request.getApplicationId());
            target.setApplicationId(request.getApplicationId());
        } else {
            target.setApplicationId(null);
        }
        target.setStartLocationId(request.getStartLocationId());
        target.setDestinationLocationId(request.getDestinationLocationId());
        target.setDispatchPurpose(ValueFormats.trimToNull(request.getDispatchPurpose(), 1000, "派车事由"));
        target.setPassengerSnapshot(ValueFormats.trimToNull(request.getPassengerSnapshot(), 4000, "乘车人员快照"));
        target.setRemark(ValueFormats.trimToNull(request.getRemark(), 1000, "备注"));
    }

    // ------------------------------------------------------------ 状态动作

    @Override
    public void confirm(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long dispatchId = ValueFormats.requireId(id, "派车单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDispatchConstants.ACTION_CONFIRM,
                str(companyId), str(dispatchId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDispatch current = requireDispatch(companyId, dispatchId);
        if (!VehicleDispatchConstants.STATUS_DRAFT.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅草稿派车单可确认，当前状态：" + current.getDispatchStatus());
        }
        if (current.getPlannedDepartureAt() == null || current.getPlannedReturnAt() == null) {
            throw new ServiceException("确认派车前必须填写计划出发时间和计划返回时间");
        }
        txService.confirm(companyId, dispatchId, operator, key, fingerprint);
    }

    @Override
    public void start(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long dispatchId = ValueFormats.requireId(id, "派车单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDispatchConstants.ACTION_START,
                str(companyId), str(dispatchId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDispatch current = requireDispatch(companyId, dispatchId);
        if (!VehicleDispatchConstants.STATUS_CONFIRMED.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅已确认的派车单可开始执行，当前状态：" + current.getDispatchStatus());
        }
        VehicleDispatch patch = new VehicleDispatch();
        patch.setDispatchStatus(VehicleDispatchConstants.STATUS_IN_PROGRESS);
        txService.transition(companyId, dispatchId, VehicleDispatchConstants.STATUS_CONFIRMED, patch,
                VehicleDispatchConstants.ACTION_START, null, operator, key, fingerprint);
    }

    @Override
    public void markReturned(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long dispatchId = ValueFormats.requireId(id, "派车单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDispatchConstants.ACTION_RETURN,
                str(companyId), str(dispatchId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDispatch current = requireDispatch(companyId, dispatchId);
        if (!VehicleDispatchConstants.STATUS_IN_PROGRESS.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅执行中的派车单可登记归还，当前状态：" + current.getDispatchStatus());
        }
        VehicleDispatch patch = new VehicleDispatch();
        patch.setDispatchStatus(VehicleDispatchConstants.STATUS_RETURNED);
        txService.transition(companyId, dispatchId, VehicleDispatchConstants.STATUS_IN_PROGRESS, patch,
                VehicleDispatchConstants.ACTION_RETURN, null, operator, key, fingerprint);
    }

    @Override
    public void complete(Long companyIdRaw, Long id, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long dispatchId = ValueFormats.requireId(id, "派车单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDispatchConstants.ACTION_COMPLETE,
                str(companyId), str(dispatchId)));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDispatch current = requireDispatch(companyId, dispatchId);
        if (!VehicleDispatchConstants.STATUS_RETURNED.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅已归还的派车单可完成，当前状态：" + current.getDispatchStatus());
        }
        txService.complete(companyId, dispatchId, operator, key, fingerprint);
    }

    @Override
    public void cancel(Long companyIdRaw, Long id, VehicleActionRequest request, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long companyId = requireCompany(companyIdRaw);
        Long dispatchId = ValueFormats.requireId(id, "派车单ID");
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String key = idempotencyGuard.requireKey(rawKey);
        String reason = actionReason(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ, VehicleDispatchConstants.ACTION_CANCEL,
                str(companyId), str(dispatchId), reason));
        if (idempotencyGuard.findReplayResult(BIZ, key, fingerprint) != null) {
            return;
        }
        VehicleDispatch current = requireDispatch(companyId, dispatchId);
        if (!VehicleDispatchConstants.CANCELLABLE_STATUSES.contains(current.getDispatchStatus())) {
            throw new ServiceException("当前状态不可取消，当前状态：" + current.getDispatchStatus());
        }
        txService.cancel(companyId, dispatchId, reason, operator, key, fingerprint);
    }

    // ------------------------------------------------------------ 内部方法

    private VehicleDispatch requireDispatch(Long companyId, Long id) {
        Long dispatchId = ValueFormats.requireId(id, "派车单ID");
        VehicleDispatch dispatch = txService.selectInCompany(companyId, dispatchId);
        if (dispatch == null) {
            throw new ServiceException("派车单不存在或无权访问");
        }
        return dispatch;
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
            throw new ServiceException("车辆已报废，不能派车");
        }
        return vehicle;
    }

    private VehicleDriver requireActiveDriver(Long companyId, Long driverId) {
        ValueFormats.requireId(driverId, "驾驶员ID");
        VehicleDriver driver = vehicleDriverMapper.selectById(driverId);
        if (driver == null || !companyId.equals(driver.getCompanyId())) {
            throw new ServiceException("驾驶员不存在或无权访问");
        }
        if (!VehicleDriverConstants.STATUS_ACTIVE.equals(driver.getDriverStatus())) {
            throw new ServiceException("驾驶员不是在岗状态（ACTIVE），不能指派");
        }
        return driver;
    }

    private VehicleApplication requireApplicationExists(Long companyId, Long applicationId) {
        ValueFormats.requireId(applicationId, "用车申请ID");
        VehicleApplication application = applicationMapper.selectOne(Wrappers.<VehicleApplication>lambdaQuery()
                .eq(VehicleApplication::getId, applicationId)
                .eq(VehicleApplication::getCompanyId, companyId)
                .last("LIMIT 1"));
        if (application == null) {
            throw new ServiceException("关联用车申请不存在或无权访问");
        }
        return application;
    }

    private String upsertFingerprint(String action, Long companyId, Long id, VehicleDispatchUpsertRequest request) {
        return RequestFingerprint.of(Arrays.asList(BIZ, action, str(companyId), str(id),
                str(request.getSiteId()), str(request.getApplicationId()), str(request.getVehicleId()),
                str(request.getDriverId()), trim(request.getDispatchType()), trim(request.getDispatchSource()),
                str(request.getDispatchDate()), str(request.getPlannedDepartureAt()),
                str(request.getPlannedReturnAt()), str(request.getStartLocationId()),
                str(request.getDestinationLocationId()), trim(request.getDispatchPurpose()),
                trim(request.getPassengerSnapshot()), trim(request.getRemark())));
    }

    private static String normalizeDispatchType(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("派车类型不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDispatchConstants.DISPATCH_TYPES.contains(normalized)) {
            throw new ServiceException("派车类型不正确，仅支持 OFFICIAL/LOGISTICS/PLANT/TASK/SELF_USE");
        }
        return normalized;
    }

    private static String normalizeDispatchSource(String value) {
        if (!StringUtils.hasText(value)) {
            throw new ServiceException("派车来源不能为空");
        }
        String normalized = value.trim().toUpperCase();
        if (!VehicleDispatchConstants.DISPATCH_SOURCES.contains(normalized)) {
            throw new ServiceException("派车来源不正确，仅支持 APPLICATION/TASK/SELF_REGISTER/MANUAL");
        }
        return normalized;
    }

    private static String actionReason(VehicleActionRequest request) {
        if (request == null) {
            return null;
        }
        String reason = firstNonBlank(request.getReason(), request.getComment(), request.getRemark());
        return ValueFormats.trimToNull(reason, 1000, "取消原因");
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private VehicleDispatchVO toVO(VehicleDispatch dispatch) {
        VehicleDispatchVO vo = new VehicleDispatchVO();
        vo.setId(ValueFormats.id(dispatch.getId()));
        vo.setCompanyId(ValueFormats.id(dispatch.getCompanyId()));
        vo.setSiteId(ValueFormats.id(dispatch.getSiteId()));
        vo.setDispatchNo(dispatch.getDispatchNo());
        vo.setApplicationId(ValueFormats.id(dispatch.getApplicationId()));
        vo.setVehicleId(ValueFormats.id(dispatch.getVehicleId()));
        vo.setDriverId(ValueFormats.id(dispatch.getDriverId()));
        vo.setDispatchType(dispatch.getDispatchType());
        vo.setDispatchSource(dispatch.getDispatchSource());
        vo.setDispatchDate(dispatch.getDispatchDate() == null ? null : dispatch.getDispatchDate().toString());
        vo.setPlannedDepartureAt(ValueFormats.dateTime(dispatch.getPlannedDepartureAt()));
        vo.setPlannedReturnAt(ValueFormats.dateTime(dispatch.getPlannedReturnAt()));
        vo.setStartLocationId(ValueFormats.id(dispatch.getStartLocationId()));
        vo.setDestinationLocationId(ValueFormats.id(dispatch.getDestinationLocationId()));
        vo.setDispatchPurpose(dispatch.getDispatchPurpose());
        vo.setPassengerSnapshot(dispatch.getPassengerSnapshot());
        vo.setDispatchStatus(dispatch.getDispatchStatus());
        vo.setConfirmedBy(ValueFormats.id(dispatch.getConfirmedBy()));
        vo.setConfirmedAt(ValueFormats.dateTime(dispatch.getConfirmedAt()));
        vo.setRemark(dispatch.getRemark());
        vo.setVersion(dispatch.getVersion());
        vo.setCreatedBy(ValueFormats.id(dispatch.getCreatedBy()));
        vo.setCreatedAt(ValueFormats.dateTime(dispatch.getCreatedAt()));
        vo.setUpdatedAt(ValueFormats.dateTime(dispatch.getUpdatedAt()));
        return vo;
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
