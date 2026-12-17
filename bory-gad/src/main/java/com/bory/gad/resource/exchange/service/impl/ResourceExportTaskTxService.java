package com.bory.gad.resource.exchange.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.exchange.constants.ExchangeConstants;
import com.bory.gad.resource.exchange.domain.ResourceExportTask;
import com.bory.gad.resource.exchange.mapper.ResourceExportTaskMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 资源导出任务写事务：创建、完成、失败、过期状态迁移与审计/幂等键同事务；
 * 所有 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceExportTaskTxService {

    static final String BIZ = ExchangeConstants.BIZ_EXPORT;

    private static final String EXPORT_LABEL = "GAD资源导出任务";

    private static final int STATUS_REASON_MAX_LENGTH = ExchangeConstants.AUDIT_REASON_MAX_LEN;

    private final ResourceExportTaskMapper exportTaskMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceExportTaskTxService(ResourceExportTaskMapper exportTaskMapper,
                                       AuditTrail auditTrail,
                                       IdempotencyGuard idempotencyGuard) {
        this.exportTaskMapper = exportTaskMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceExportTask task, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(ExchangeConstants.EXPORT_STATUS_PENDING);
        task.setOperatorId(operator.getOperatorId());
        task.setRequestedAt(now);
        task.setCreatedAt(now);
        try {
            exportTaskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导出任务编号已存在");
        }
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_BUSINESS,
                null, ExchangeConstants.EXPORT_STATUS_PENDING, ExchangeConstants.ACTION_CREATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(),
                task.getCompanyId(), operator.getOperatorId());
        return task.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ResourceExportTask current, int totalRows, Long fileRelationId,
                         LocalDateTime expireAt, OperatorContext operator,
                         String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exportTaskMapper.update(null, Wrappers.<ResourceExportTask>lambdaUpdate()
                .set(ResourceExportTask::getStatus, ExchangeConstants.EXPORT_STATUS_COMPLETED)
                .set(ResourceExportTask::getTotalRows, totalRows)
                .set(ResourceExportTask::getFileRelationId, fileRelationId)
                .set(ResourceExportTask::getExpireAt, expireAt)
                .set(ResourceExportTask::getCompletedAt, now)
                .set(ResourceExportTask::getErrorMessage, null)
                .eq(ResourceExportTask::getId, current.getId())
                .eq(ResourceExportTask::getCompanyId, current.getCompanyId())
                .eq(ResourceExportTask::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXPORT_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), ExchangeConstants.EXPORT_STATUS_COMPLETED,
                ExchangeConstants.ACTION_COMPLETE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void fail(ResourceExportTask current, String errorMessage, OperatorContext operator,
                     String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exportTaskMapper.update(null, Wrappers.<ResourceExportTask>lambdaUpdate()
                .set(ResourceExportTask::getStatus, ExchangeConstants.EXPORT_STATUS_FAILED)
                .set(ResourceExportTask::getErrorMessage, errorMessage)
                .set(ResourceExportTask::getCompletedAt, now)
                .eq(ResourceExportTask::getId, current.getId())
                .eq(ResourceExportTask::getCompanyId, current.getCompanyId())
                .eq(ResourceExportTask::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXPORT_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), ExchangeConstants.EXPORT_STATUS_FAILED,
                ExchangeConstants.ACTION_FAIL, operator,
                ExchangeSupport.truncate(errorMessage, STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void expire(ResourceExportTask current, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exportTaskMapper.update(null, Wrappers.<ResourceExportTask>lambdaUpdate()
                .set(ResourceExportTask::getStatus, ExchangeConstants.EXPORT_STATUS_EXPIRED)
                .set(ResourceExportTask::getExpireAt, now)
                .eq(ResourceExportTask::getId, current.getId())
                .eq(ResourceExportTask::getCompanyId, current.getCompanyId())
                .eq(ResourceExportTask::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXPORT_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), ExchangeConstants.EXPORT_STATUS_EXPIRED,
                ExchangeConstants.ACTION_EXPIRE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
