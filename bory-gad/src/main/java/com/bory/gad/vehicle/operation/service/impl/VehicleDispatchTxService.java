package com.bory.gad.vehicle.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.vehicle.operation.constants.VehicleApplicationConstants;
import com.bory.gad.vehicle.operation.constants.VehicleDispatchConstants;
import com.bory.gad.vehicle.operation.domain.VehicleApplication;
import com.bory.gad.vehicle.operation.domain.VehicleDispatch;
import com.bory.gad.vehicle.operation.mapper.VehicleDispatchMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆派车单写事务（gad_vehicle_dispatch），含跨表联动。
 *
 * <p>确认派车（confirm）在事务内完成：DRAFT → CONFIRMED 的 CAS、同车辆/驾驶员重叠时段防重校验
 * （业务规则 09.5 #4：同一车辆或驾驶员在重叠时间段内已被派车则拒绝）、关联用车申请 APPROVED 校验与
 * 申请状态 APPROVED → DISPATCHED 联动；完成（complete）同事务联动申请 DISPATCHED → COMPLETED；
 * 取消已确认派车（cancel）同事务回滚申请 DISPATCHED → APPROVED 并释放车辆/驾驶员。
 */
@Service
public class VehicleDispatchTxService {

    static final String BIZ = VehicleDispatchConstants.BIZ_DISPATCH;

    private static final String LABEL = "GAD车辆派车单";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleDispatchMapper dispatchMapper;

    private final VehicleApplicationTxService applicationTxService;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleDispatchTxService(VehicleDispatchMapper dispatchMapper,
                                    VehicleApplicationTxService applicationTxService,
                                    AuditTrail auditTrail, IdempotencyGuard idempotencyGuard) {
        this.dispatchMapper = dispatchMapper;
        this.applicationTxService = applicationTxService;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleDispatch dispatch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        dispatch.setCreatedAt(now);
        dispatch.setUpdatedAt(now);
        try {
            dispatchMapper.insert(dispatch);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("派车单编号已存在");
        }
        auditTrail.logStatus(dispatch.getCompanyId(), BIZ, dispatch.getId(), StatusLog.DIM_BUSINESS,
                null, dispatch.getDispatchStatus(), VehicleDispatchConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, dispatch.getId(),
                dispatch.getCompanyId(), operator.getOperatorId());
        return dispatch.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDraft(Long companyId, VehicleDispatch current, VehicleDispatch patch,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = dispatchMapper.update(null, Wrappers.<VehicleDispatch>lambdaUpdate()
                .set(VehicleDispatch::getSiteId, patch.getSiteId())
                .set(VehicleDispatch::getApplicationId, patch.getApplicationId())
                .set(VehicleDispatch::getVehicleId, patch.getVehicleId())
                .set(VehicleDispatch::getDriverId, patch.getDriverId())
                .set(VehicleDispatch::getDispatchType, patch.getDispatchType())
                .set(VehicleDispatch::getDispatchSource, patch.getDispatchSource())
                .set(VehicleDispatch::getDispatchDate, patch.getDispatchDate())
                .set(VehicleDispatch::getPlannedDepartureAt, patch.getPlannedDepartureAt())
                .set(VehicleDispatch::getPlannedReturnAt, patch.getPlannedReturnAt())
                .set(VehicleDispatch::getStartLocationId, patch.getStartLocationId())
                .set(VehicleDispatch::getDestinationLocationId, patch.getDestinationLocationId())
                .set(VehicleDispatch::getDispatchPurpose, patch.getDispatchPurpose())
                .set(VehicleDispatch::getPassengerSnapshot, patch.getPassengerSnapshot())
                .set(VehicleDispatch::getRemark, patch.getRemark())
                .set(VehicleDispatch::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleDispatch::getId, current.getId())
                .eq(VehicleDispatch::getCompanyId, companyId)
                .eq(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getDispatchStatus(), current.getDispatchStatus(),
                VehicleDispatchConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleDispatch patch,
                           String actionCode, String reason, OperatorContext operator,
                           String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = dispatchMapper.update(null, Wrappers.<VehicleDispatch>lambdaUpdate()
                .set(VehicleDispatch::getDispatchStatus, patch.getDispatchStatus())
                .set(VehicleDispatch::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleDispatch::getId, id)
                .eq(VehicleDispatch::getCompanyId, companyId)
                .eq(VehicleDispatch::getDispatchStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getDispatchStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    /**
     * 确认派车：DRAFT → CONFIRMED。
     *
     * <p>事务内顺序：① 重读派车单并校验状态与计划时间；② 同车辆/驾驶员重叠时段防重；
     * ③ 关联用车申请状态校验与申请防重；④ 派车单 CAS；⑤ 申请 APPROVED → DISPATCHED。
     * 任一步失败整体回滚（含幂等键释放）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long companyId, Long dispatchId, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        VehicleDispatch current = selectInCompany(companyId, dispatchId);
        if (current == null) {
            throw new ServiceException("派车单不存在或无权访问");
        }
        if (!VehicleDispatchConstants.STATUS_DRAFT.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅草稿派车单可确认，当前状态：" + current.getDispatchStatus());
        }
        LocalDateTime plannedDepartureAt = current.getPlannedDepartureAt();
        LocalDateTime plannedReturnAt = current.getPlannedReturnAt();
        if (plannedDepartureAt == null || plannedReturnAt == null) {
            throw new ServiceException("确认派车前必须填写计划出发时间和计划返回时间");
        }
        if (!plannedReturnAt.isAfter(plannedDepartureAt)) {
            throw new ServiceException("计划返回时间必须晚于计划出发时间");
        }
        Long conflicts = dispatchMapper.selectCount(Wrappers.<VehicleDispatch>lambdaQuery()
                .eq(VehicleDispatch::getCompanyId, companyId)
                .ne(VehicleDispatch::getId, dispatchId)
                .in(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.ACTIVE_DISPATCH_STATUSES)
                .lt(VehicleDispatch::getPlannedDepartureAt, plannedReturnAt)
                .gt(VehicleDispatch::getPlannedReturnAt, plannedDepartureAt)
                .and(w -> {
                    w.eq(VehicleDispatch::getVehicleId, current.getVehicleId());
                    if (current.getDriverId() != null) {
                        w.or().eq(VehicleDispatch::getDriverId, current.getDriverId());
                    }
                }));
        if (conflicts != null && conflicts > 0L) {
            throw new ServiceException("同一车辆或驾驶员在重叠时间段内已被派车，不能重复派车");
        }
        if (current.getApplicationId() != null) {
            VehicleApplication application = applicationTxService.selectInCompany(companyId,
                    current.getApplicationId());
            if (application == null) {
                throw new ServiceException("关联用车申请不存在或无权访问");
            }
            if (!VehicleApplicationConstants.STATUS_APPROVED.equals(application.getApplicationStatus())) {
                throw new ServiceException("关联用车申请状态不是已审核通过，不能派车，当前状态："
                        + application.getApplicationStatus());
            }
            Long active = dispatchMapper.selectCount(Wrappers.<VehicleDispatch>lambdaQuery()
                    .eq(VehicleDispatch::getCompanyId, companyId)
                    .eq(VehicleDispatch::getApplicationId, current.getApplicationId())
                    .ne(VehicleDispatch::getId, dispatchId)
                    .notIn(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.CLOSED_DISPATCH_STATUSES));
            if (active != null && active > 0L) {
                throw new ServiceException("该用车申请已存在有效派车单，不能重复派车");
            }
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = dispatchMapper.update(null, Wrappers.<VehicleDispatch>lambdaUpdate()
                .set(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.STATUS_CONFIRMED)
                .set(VehicleDispatch::getConfirmedBy, operator.getOperatorId())
                .set(VehicleDispatch::getConfirmedAt, now)
                .set(VehicleDispatch::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleDispatch::getId, dispatchId)
                .eq(VehicleDispatch::getCompanyId, companyId)
                .eq(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (current.getApplicationId() != null) {
            applicationTxService.markDispatched(companyId, current.getApplicationId(),
                    current.getVehicleId(), current.getDriverId(), operator.getOperatorId());
        }
        auditTrail.logStatus(companyId, BIZ, dispatchId, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_DRAFT, VehicleDispatchConstants.STATUS_CONFIRMED,
                VehicleDispatchConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, dispatchId, companyId,
                operator.getOperatorId());
    }

    /**
     * 完成派车：RETURNED → COMPLETED，同事务联动关联用车申请 DISPATCHED → COMPLETED。
     */
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long companyId, Long dispatchId, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        VehicleDispatch current = selectInCompany(companyId, dispatchId);
        if (current == null) {
            throw new ServiceException("派车单不存在或无权访问");
        }
        if (!VehicleDispatchConstants.STATUS_RETURNED.equals(current.getDispatchStatus())) {
            throw new ServiceException("仅已归还的派车单可完成，当前状态：" + current.getDispatchStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = dispatchMapper.update(null, Wrappers.<VehicleDispatch>lambdaUpdate()
                .set(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.STATUS_COMPLETED)
                .set(VehicleDispatch::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleDispatch::getId, dispatchId)
                .eq(VehicleDispatch::getCompanyId, companyId)
                .eq(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.STATUS_RETURNED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (current.getApplicationId() != null) {
            applicationTxService.completeDispatchedIfAny(companyId, current.getApplicationId());
        }
        auditTrail.logStatus(companyId, BIZ, dispatchId, StatusLog.DIM_BUSINESS,
                VehicleDispatchConstants.STATUS_RETURNED, VehicleDispatchConstants.STATUS_COMPLETED,
                VehicleDispatchConstants.ACTION_COMPLETE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, dispatchId, companyId,
                operator.getOperatorId());
    }

    /**
     * 取消派车：DRAFT/CONFIRMED → CANCELLED；取消已确认派车时同事务回滚关联申请 DISPATCHED → APPROVED。
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long companyId, Long dispatchId, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        VehicleDispatch current = selectInCompany(companyId, dispatchId);
        if (current == null) {
            throw new ServiceException("派车单不存在或无权访问");
        }
        String status = current.getDispatchStatus();
        if (!VehicleDispatchConstants.CANCELLABLE_STATUSES.contains(status)) {
            throw new ServiceException("当前状态不可取消，当前状态：" + status);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = dispatchMapper.update(null, Wrappers.<VehicleDispatch>lambdaUpdate()
                .set(VehicleDispatch::getDispatchStatus, VehicleDispatchConstants.STATUS_CANCELLED)
                .set(VehicleDispatch::getUpdatedAt, now)
                .setSql("version = version + 1")
                .eq(VehicleDispatch::getId, dispatchId)
                .eq(VehicleDispatch::getCompanyId, companyId)
                .eq(VehicleDispatch::getDispatchStatus, status));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        if (VehicleDispatchConstants.STATUS_CONFIRMED.equals(status) && current.getApplicationId() != null) {
            applicationTxService.revertDispatched(companyId, current.getApplicationId());
        }
        auditTrail.logStatus(companyId, BIZ, dispatchId, StatusLog.DIM_BUSINESS, status,
                VehicleDispatchConstants.STATUS_CANCELLED, VehicleDispatchConstants.ACTION_CANCEL,
                operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, dispatchId, companyId,
                operator.getOperatorId());
    }

    public IPage<VehicleDispatch> selectPage(Page<VehicleDispatch> page,
                                             LambdaQueryWrapper<VehicleDispatch> wrapper) {
        return dispatchMapper.selectPage(page, wrapper);
    }

    public VehicleDispatch selectInCompany(Long companyId, Long id) {
        return dispatchMapper.selectOne(Wrappers.<VehicleDispatch>lambdaQuery()
                .eq(VehicleDispatch::getId, id)
                .eq(VehicleDispatch::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
