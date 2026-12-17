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
import com.bory.gad.report.run.domain.ReportRun;
import com.bory.gad.report.run.mapper.ReportRunMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 报表运行记录写事务：run_no 与主档同事务走统一编码引擎（GAD_REPORT_RUN），
 * (company_id, run_no) 唯一；状态机 PENDING→RUNNING→SUCCESS/FAILED/CANCELLED，PENDING→CANCELLED，
 * 终态不可再流转；全程行锁 + CAS，不物理删除，写审计(GAD_REPORT_RUN)与幂等记录。
 */
@Service
public class ReportRunTxService {

    private static final String BIZ = ReportRunConstants.BIZ_RUN;

    private static final String LABEL = "报表运行记录";

    private final ReportRunMapper runMapper;

    private final BusinessNumberGenerator numberGenerator;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ReportRunTxService(ReportRunMapper runMapper,
                              BusinessNumberGenerator numberGenerator,
                              AuditTrail auditTrail,
                              IdempotencyGuard idempotencyGuard) {
        this.runMapper = runMapper;
        this.numberGenerator = numberGenerator;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ReportRun run, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        run.setId(null);
        run.setRunNo(numberGenerator.next(ReportRunConstants.NUMBER_RUN, null));
        run.setExecutionStatus(ReportRunConstants.RUN_STATUS_PENDING);
        run.setCreatedAt(now);
        try {
            runMapper.insert(run);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("报表运行编号已存在");
        }
        auditTrail.logStatus(run.getCompanyId(), BIZ, run.getId(), StatusLog.DIM_BUSINESS,
                null, ReportRunConstants.RUN_STATUS_PENDING, ReportRunConstants.ACTION_CREATE,
                operator, ReportRunSupport.truncate(reason,
                        ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, run.getId(),
                run.getCompanyId(), operator.getOperatorId());
        return run.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void start(ReportRun current, String reason, OperatorContext operator,
                      String idempotencyKey, String fingerprint) {
        ReportRun locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.RUN_STATUS_PENDING.equals(locked.getExecutionStatus())) {
            throw new ServiceException("仅待执行(PENDING)的报表运行可开始，当前状态："
                    + locked.getExecutionStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = runMapper.update(null, Wrappers.<ReportRun>lambdaUpdate()
                .set(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_RUNNING)
                .set(ReportRun::getStartedAt, now)
                .eq(ReportRun::getId, locked.getId())
                .eq(ReportRun::getCompanyId, locked.getCompanyId())
                .eq(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_PENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.RUN_STATUS_PENDING, ReportRunConstants.RUN_STATUS_RUNNING,
                ReportRunConstants.ACTION_START, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void complete(ReportRun current, long resultCount, long executionDurationMs,
                         String reason, OperatorContext operator, String idempotencyKey,
                         String fingerprint) {
        ReportRun locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.RUN_STATUS_RUNNING.equals(locked.getExecutionStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的报表运行可完成，当前状态："
                    + locked.getExecutionStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = runMapper.update(null, Wrappers.<ReportRun>lambdaUpdate()
                .set(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_SUCCESS)
                .set(ReportRun::getResultCount, resultCount)
                .set(ReportRun::getExecutionDurationMs, executionDurationMs)
                .set(ReportRun::getCompletedAt, now)
                .eq(ReportRun::getId, locked.getId())
                .eq(ReportRun::getCompanyId, locked.getCompanyId())
                .eq(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_RUNNING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.RUN_STATUS_RUNNING, ReportRunConstants.RUN_STATUS_SUCCESS,
                ReportRunConstants.ACTION_COMPLETE, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void fail(ReportRun current, String errorMessage, String reason,
                     OperatorContext operator, String idempotencyKey, String fingerprint) {
        ReportRun locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.RUN_STATUS_RUNNING.equals(locked.getExecutionStatus())) {
            throw new ServiceException("仅执行中(RUNNING)的报表运行可标记失败，当前状态："
                    + locked.getExecutionStatus());
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = runMapper.update(null, Wrappers.<ReportRun>lambdaUpdate()
                .set(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_FAILED)
                .set(ReportRun::getErrorMessage, errorMessage)
                .set(ReportRun::getCompletedAt, now)
                .eq(ReportRun::getId, locked.getId())
                .eq(ReportRun::getCompanyId, locked.getCompanyId())
                .eq(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_RUNNING));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                ReportRunConstants.RUN_STATUS_RUNNING, ReportRunConstants.RUN_STATUS_FAILED,
                ReportRunConstants.ACTION_FAIL, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ReportRun current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        ReportRun locked = requireLocked(current.getId(), current.getCompanyId());
        if (!ReportRunConstants.canRunTransit(locked.getExecutionStatus(),
                ReportRunConstants.RUN_STATUS_CANCELLED)) {
            throw new ServiceException("当前状态 " + locked.getExecutionStatus()
                    + " 不允许取消报表运行");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = runMapper.update(null, Wrappers.<ReportRun>lambdaUpdate()
                .set(ReportRun::getExecutionStatus, ReportRunConstants.RUN_STATUS_CANCELLED)
                .set(ReportRun::getCompletedAt, now)
                .eq(ReportRun::getId, locked.getId())
                .eq(ReportRun::getCompanyId, locked.getCompanyId())
                .eq(ReportRun::getExecutionStatus, locked.getExecutionStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                locked.getExecutionStatus(), ReportRunConstants.RUN_STATUS_CANCELLED,
                ReportRunConstants.ACTION_CANCEL, operator,
                ReportRunSupport.truncate(reason, ReportRunConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    private ReportRun requireLocked(Long id, Long companyId) {
        ReportRun locked = runMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("报表运行记录不存在或无权访问");
        }
        return locked;
    }
}
