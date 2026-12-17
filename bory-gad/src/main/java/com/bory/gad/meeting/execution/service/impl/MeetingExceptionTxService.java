package com.bory.gad.meeting.execution.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import com.bory.gad.meeting.execution.domain.MeetingException;
import com.bory.gad.meeting.execution.mapper.MeetingExceptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 会议现场异常写事务（gad_meeting_exception）：
 * OPEN →(assign) PROCESSING →(resolve) RESOLVED →(verify) CLOSED，仅 OPEN/PROCESSING 可编辑。
 *
 * <p>表无 data_version 列，使用 {@code id + company_id + status = 当前状态} 作为 CAS 条件，
 * 影响 0 行由 {@link OptimisticLockUtils#checkUpdated} 翻译为 409 CONFLICT。
 */
@Service
public class MeetingExceptionTxService {

    static final String BIZ = MeetingExecutionConstants.BIZ_EXCEPTION;

    private static final String EXCEPTION_LABEL = "GAD会议现场异常";

    private static final int STATUS_REASON_MAX_LENGTH =
            MeetingExecutionConstants.STATUS_LOG_REASON_MAX_LEN;

    private final MeetingExceptionMapper exceptionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public MeetingExceptionTxService(MeetingExceptionMapper exceptionMapper,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard) {
        this.exceptionMapper = exceptionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 登记

    @Transactional(rollbackFor = Exception.class)
    public Long create(MeetingException exception, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        exception.setStatus(MeetingExecutionConstants.EXCEPTION_STATUS_OPEN);
        exception.setCreatedAt(now);
        try {
            exceptionMapper.insert(exception);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("异常编号已存在");
        }
        auditTrail.logStatus(exception.getCompanyId(), BIZ, exception.getId(), StatusLog.DIM_BUSINESS,
                null, MeetingExecutionConstants.EXCEPTION_STATUS_OPEN,
                MeetingExecutionConstants.ACTION_CREATE, operator,
                MeetingExecutionSupport.defaultIfBlank(exception.getDescription(),
                        "登记会议现场异常", STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, exception.getId(),
                exception.getCompanyId(), operator.getOperatorId());
        return exception.getId();
    }

    // ------------------------------------------------------------ 编辑（仅 OPEN/PROCESSING）

    @Transactional(rollbackFor = Exception.class)
    public void update(MeetingException current, MeetingException patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<MeetingException>lambdaUpdate()
                .set(MeetingException::getExceptionType, patch.getExceptionType())
                .set(MeetingException::getSeverity, patch.getSeverity())
                .set(MeetingException::getDescription, patch.getDescription())
                .set(MeetingException::getOccurredAt, patch.getOccurredAt())
                .eq(MeetingException::getId, current.getId())
                .eq(MeetingException::getCompanyId, current.getCompanyId())
                .eq(MeetingException::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(),
                MeetingExecutionConstants.ACTION_UPDATE, operator, "编辑会议现场异常");
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 指派 OPEN/PROCESSING → PROCESSING

    @Transactional(rollbackFor = Exception.class)
    public void assign(MeetingException current, Long assignedTo, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<MeetingException>lambdaUpdate()
                .set(MeetingException::getStatus, MeetingExecutionConstants.EXCEPTION_STATUS_PROCESSING)
                .set(MeetingException::getAssignedTo, assignedTo)
                .eq(MeetingException::getId, current.getId())
                .eq(MeetingException::getCompanyId, current.getCompanyId())
                .eq(MeetingException::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        String defaultReason = "指派异常处理责任人：" + assignedTo;
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), MeetingExecutionConstants.EXCEPTION_STATUS_PROCESSING,
                MeetingExecutionConstants.ACTION_ASSIGN, operator,
                MeetingExecutionSupport.defaultIfBlank(reason, defaultReason, STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 解决 PROCESSING → RESOLVED

    @Transactional(rollbackFor = Exception.class)
    public void resolve(MeetingException current, String resolution, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<MeetingException>lambdaUpdate()
                .set(MeetingException::getStatus, MeetingExecutionConstants.EXCEPTION_STATUS_RESOLVED)
                .set(MeetingException::getResolution, resolution)
                .set(MeetingException::getResolvedBy, operator.getOperatorId())
                .set(MeetingException::getResolvedAt, now)
                .eq(MeetingException::getId, current.getId())
                .eq(MeetingException::getCompanyId, current.getCompanyId())
                .eq(MeetingException::getStatus, MeetingExecutionConstants.EXCEPTION_STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.EXCEPTION_STATUS_PROCESSING,
                MeetingExecutionConstants.EXCEPTION_STATUS_RESOLVED,
                MeetingExecutionConstants.ACTION_RESOLVE, operator,
                MeetingExecutionSupport.truncate(resolution, STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 复核关闭 RESOLVED → CLOSED

    @Transactional(rollbackFor = Exception.class)
    public void verify(MeetingException current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<MeetingException>lambdaUpdate()
                .set(MeetingException::getStatus, MeetingExecutionConstants.EXCEPTION_STATUS_CLOSED)
                .set(MeetingException::getVerifiedBy, operator.getOperatorId())
                .set(MeetingException::getVerifiedAt, now)
                .eq(MeetingException::getId, current.getId())
                .eq(MeetingException::getCompanyId, current.getCompanyId())
                .eq(MeetingException::getStatus, MeetingExecutionConstants.EXCEPTION_STATUS_RESOLVED));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                MeetingExecutionConstants.EXCEPTION_STATUS_RESOLVED,
                MeetingExecutionConstants.EXCEPTION_STATUS_CLOSED,
                MeetingExecutionConstants.ACTION_VERIFY, operator,
                MeetingExecutionSupport.defaultIfBlank(reason,
                        MeetingExecutionConstants.DEFAULT_VERIFY_REASON, STATUS_REASON_MAX_LENGTH));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }
}
