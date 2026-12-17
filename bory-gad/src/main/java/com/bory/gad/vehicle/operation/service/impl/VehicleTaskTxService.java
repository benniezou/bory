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
import com.bory.gad.vehicle.operation.constants.VehicleTaskConstants;
import com.bory.gad.vehicle.operation.domain.VehicleTask;
import com.bory.gad.vehicle.operation.mapper.VehicleTaskMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 车辆任务写事务（gad_vehicle_task）。
 *
 * <p>登记（REGISTERED）、指派（REGISTERED → ASSIGNED，显式覆盖车辆与驾驶员可为空）、
 * 开始/完成/取消的 CAS 更新与状态留痕、幂等键同事务；该表无 version 列，CAS 以 task_status 为条件。
 */
@Service
public class VehicleTaskTxService {

    static final String BIZ = VehicleTaskConstants.BIZ_TASK;

    private static final String LABEL = "GAD车辆任务";

    /** gad_status_log.reason 为 VARCHAR(500)，超长截断后再落审计。 */
    private static final int STATUS_REASON_MAX_LENGTH = 500;

    private final VehicleTaskMapper taskMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public VehicleTaskTxService(VehicleTaskMapper taskMapper, AuditTrail auditTrail,
                                IdempotencyGuard idempotencyGuard) {
        this.taskMapper = taskMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(VehicleTask task, OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        try {
            taskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("车辆任务编号已存在");
        }
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_BUSINESS,
                null, task.getTaskStatus(), VehicleTaskConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(), task.getCompanyId(),
                operator.getOperatorId());
        return task.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRegistered(Long companyId, VehicleTask current, VehicleTask patch,
                                 OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<VehicleTask>lambdaUpdate()
                .set(VehicleTask::getSiteId, patch.getSiteId())
                .set(VehicleTask::getTaskType, patch.getTaskType())
                .set(VehicleTask::getTaskName, patch.getTaskName())
                .set(VehicleTask::getTaskDescription, patch.getTaskDescription())
                .set(VehicleTask::getVehicleId, patch.getVehicleId())
                .set(VehicleTask::getDriverId, patch.getDriverId())
                .set(VehicleTask::getPlannedStartAt, patch.getPlannedStartAt())
                .set(VehicleTask::getPlannedEndAt, patch.getPlannedEndAt())
                .set(VehicleTask::getStartLocationId, patch.getStartLocationId())
                .set(VehicleTask::getEndLocationId, patch.getEndLocationId())
                .set(VehicleTask::getRemark, patch.getRemark())
                .set(VehicleTask::getUpdatedAt, now)
                .eq(VehicleTask::getId, current.getId())
                .eq(VehicleTask::getCompanyId, companyId)
                .eq(VehicleTask::getTaskStatus, VehicleTaskConstants.STATUS_REGISTERED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getTaskStatus(), current.getTaskStatus(), VehicleTaskConstants.ACTION_UPDATE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(), companyId,
                operator.getOperatorId());
    }

    /**
     * 指派：REGISTERED → ASSIGNED，显式写入车辆与非空/空的驾驶员（允许不指派驾驶员）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long companyId, Long id, Long vehicleId, Long driverId, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = taskMapper.update(null, Wrappers.<VehicleTask>lambdaUpdate()
                .set(VehicleTask::getTaskStatus, VehicleTaskConstants.STATUS_ASSIGNED)
                .set(VehicleTask::getVehicleId, vehicleId)
                .set(VehicleTask::getDriverId, driverId)
                .set(VehicleTask::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleTask::getId, id)
                .eq(VehicleTask::getCompanyId, companyId)
                .eq(VehicleTask::getTaskStatus, VehicleTaskConstants.STATUS_REGISTERED));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS,
                VehicleTaskConstants.STATUS_REGISTERED, VehicleTaskConstants.STATUS_ASSIGNED,
                VehicleTaskConstants.ACTION_ASSIGN, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long companyId, Long id, String fromStatus, VehicleTask patch, String actionCode,
                           String reason, OperatorContext operator, String idempotencyKey, String fingerprint) {
        var wrapper = Wrappers.<VehicleTask>lambdaUpdate()
                .set(VehicleTask::getTaskStatus, patch.getTaskStatus())
                .set(patch.getConfirmedBy() != null, VehicleTask::getConfirmedBy, patch.getConfirmedBy())
                .set(patch.getConfirmedAt() != null, VehicleTask::getConfirmedAt, patch.getConfirmedAt())
                .set(VehicleTask::getUpdatedAt, LocalDateTime.now())
                .eq(VehicleTask::getId, id)
                .eq(VehicleTask::getCompanyId, companyId)
                .eq(VehicleTask::getTaskStatus, fromStatus);
        int rows = taskMapper.update(null, wrapper);
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(companyId, BIZ, id, StatusLog.DIM_BUSINESS, fromStatus,
                patch.getTaskStatus(), actionCode, operator, truncate(reason));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, id, companyId, operator.getOperatorId());
    }

    public IPage<VehicleTask> selectPage(Page<VehicleTask> page, LambdaQueryWrapper<VehicleTask> wrapper) {
        return taskMapper.selectPage(page, wrapper);
    }

    public VehicleTask selectInCompany(Long companyId, Long id) {
        return taskMapper.selectOne(Wrappers.<VehicleTask>lambdaQuery()
                .eq(VehicleTask::getId, id)
                .eq(VehicleTask::getCompanyId, companyId)
                .last("LIMIT 1"));
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= STATUS_REASON_MAX_LENGTH) {
            return value;
        }
        return value.substring(0, STATUS_REASON_MAX_LENGTH);
    }
}
