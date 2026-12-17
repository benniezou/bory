package com.bory.gad.report.run.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.report.run.constants.ReportRunConstants;
import com.bory.gad.report.run.domain.ReportExportTask;
import com.bory.gad.report.run.mapper.ReportExportTaskMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表导出任务写事务：export_no 与主档同事务走统一编码引擎（GAD_REPORT_EXPORT），
 * (company_id, export_no) 唯一；创建时固化申请人/字段/权限/脱敏快照；
 * 状态机 PENDING→RUNNING→SUCCESS/FAILED/CANCELLED，PENDING→CANCELLED，SUCCESS→EXPIRED，
 * 终态 FAILED/CANCELLED/EXPIRED 不可再流转；行锁 + CAS，不物理删除，写审计(GAD_REPORT_EXPORT_TASK)与幂等记录。
 */
@Service
public class ReportExportTaskTxService {

    private static final String BIZ = ReportRunConstants.BIZ_EXPORT_TASK;

    private static final String LABEL = "报表导出任务";

    private final ReportExportTaskMapper taskMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportExportTaskTxService(ReportExportTaskMapper taskMapper,
                                     BusinessNumberGenerator numberGenerator,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.taskMapper = taskMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportExportTask task, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        task.setId(null);
        task.setExportNo(numberGenerator.next(ReportRunConstants.NUMBER_EXPORT, null));
        task.setTaskStatus(ReportRunConstants.TASK_STATUS_PENDING);
        task.setRequestedAt(now);
        try {
            taskMapper.insert(task);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("导出任务编号已存在");
        }
        auditTrail.logStatus(task.getCompanyId(), BIZ, task.getId(), StatusLog.DIM_BUSINESS,
                null, ReportRunConstants.TASK_STATUS_PENDING, ReportRunConstants.ACTION_CREATE,
                operator, ReportRunSupport.truncate(reason,
                        ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, task.getId(),
                task.getCompanyId(), operator.getOperatorId());
        return task.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void start(ReportExportTask current, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        ReportExportTask locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.TASK_STATUS_PENDING.equals(locked.getTaskStatus())) {
            throw new ServiceException("仅待执行(PENDING)的导出任务可开始，当前状态："
                    + locked.getTaskStatus());
        }
        int rows = taskMapper.update(null, Wrappers.<ReportExportTask>lambdaUpdate()
                .set(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_RUNNING)
                .eq(ReportExportTask::getId, locked.getId())
                .eq(ReportExportTask::getCompanyId, locked.getCompanyId())
                .eq(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_PENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.TASK_STATUS_PENDING, ReportRunConstants.TASK_STATUS_RUNNING,
                ReportRunConstants.ACTION_START, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ReportExportTask current, Long fileRelationId, String fileName,
                         long fileSize, LocalDateTime expiresAt, String reason,
                         OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportExportTask locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.TASK_STATUS_RUNNING.equals(locked.getTaskStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的导出任务可完成，当前状态："
                    + locked.getTaskStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<ReportExportTask>lambdaUpdate()
                .set(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_SUCCESS)
                .set(ReportExportTask::getFileRelationId, fileRelationId)
                .set(ReportExportTask::getFileName, fileName)
                .set(ReportExportTask::getFileSize, fileSize)
                .set(ReportExportTask::getExpiresAt, expiresAt)
                .set(ReportExportTask::getCompletedAt, now)
                .eq(ReportExportTask::getId, locked.getId())
                .eq(ReportExportTask::getCompanyId, locked.getCompanyId())
                .eq(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_RUNNING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.TASK_STATUS_RUNNING, ReportRunConstants.TASK_STATUS_SUCCESS,
                ReportRunConstants.ACTION_COMPLETE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void fail(ReportExportTask current, String errorMessage, String reason,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportExportTask locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.TASK_STATUS_RUNNING.equals(locked.getTaskStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的导出任务可标记失败，当前状态："
                    + locked.getTaskStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<ReportExportTask>lambdaUpdate()
                .set(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_FAILED)
                .set(ReportExportTask::getErrorMessage, errorMessage)
                .set(ReportExportTask::getCompletedAt, now)
                .eq(ReportExportTask::getId, locked.getId())
                .eq(ReportExportTask::getCompanyId, locked.getCompanyId())
                .eq(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_RUNNING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.TASK_STATUS_RUNNING, ReportRunConstants.TASK_STATUS_FAILED,
                ReportRunConstants.ACTION_FAIL, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ReportExportTask current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        ReportExportTask locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.canTaskTransit(locked.getTaskStatus(),
                ReportRunConstants.TASK_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态 " + locked.getTaskStatus()
                    + " 不允许取消导出任务");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = taskMapper.update(null, Wrappers.<ReportExportTask>lambdaUpdate()
                .set(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_CANCELLED)
                .set(ReportExportTask::getCompletedAt, now)
                .eq(ReportExportTask::getId, locked.getId())
                .eq(ReportExportTask::getCompanyId, locked.getCompanyId())
                .eq(ReportExportTask::getTaskStatus, locked.getTaskStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getTaskStatus(), ReportRunConstants.TASK_STATUS_CANCELLED,
                ReportRunConstants.ACTION_CANCEL, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void expire(ReportExportTask current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        ReportExportTask locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.canTaskTransit(locked.getTaskStatus(),
                ReportRunConstants.TASK_STATUS_EXPIRED)) {
            throw new ServiceException("仅执行成功(SUCCESS)的导出任务可标记过期，当前状态："
                    + locked.getTaskStatus());
        }
        int rows = taskMapper.update(null, Wrappers.<ReportExportTask>lambdaUpdate()
                .set(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_EXPIRED)
                .eq(ReportExportTask::getId, locked.getId())
                .eq(ReportExportTask::getCompanyId, locked.getCompanyId())
                .eq(ReportExportTask::getTaskStatus, ReportRunConstants.TASK_STATUS_SUCCESS));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.TASK_STATUS_SUCCESS, ReportRunConstants.TASK_STATUS_EXPIRED,
                ReportRunConstants.ACTION_EXPIRE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private ReportExportTask requireLocked(Long id, Long companyId) {
        ReportExportTask locked = taskMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("报表导出任务不存在或无权访问");
        }
        return locked;
    }
}
