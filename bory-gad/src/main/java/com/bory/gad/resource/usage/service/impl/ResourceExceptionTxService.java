package com.bory.gad.resource.usage.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceException;
import com.bory.gad.resource.usage.mapper.ResourceExceptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 办公资源异常写事务：异常记录创建/修改与 OPEN→ASSIGNED→PROCESSING→RESOLVED→CLOSED
 * 状态流转 CAS、审计与幂等键同事务；任意 CAS 失败或唯一键冲突整体回滚并释放幂等键。
 */
@Service
public class ResourceExceptionTxService {

    static final String BIZ = UsageConstants.BIZ_EXCEPTION;

    private static final String EXCEPTION_LABEL = "GAD办公资源异常记录";

    private final ResourceExceptionMapper exceptionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceExceptionTxService(ResourceExceptionMapper exceptionMapper, AuditTrail auditTrail,
                                      IdempotencyGuard idempotencyGuard) {
        this.exceptionMapper = exceptionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceException exception, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        exception.setStatus(UsageConstants.EXCEPTION_STATUS_OPEN);
        exception.setReportedBy(operator.getOperatorId());
        exception.setCreatedAt(LocalDateTime.now());
        try {
            exceptionMapper.insert(exception);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("异常编号已存在");
        }
        auditTrail.logStatus(exception.getCompanyId(), BIZ, exception.getId(), StatusLog.DIM_BUSINESS,
                null, UsageConstants.EXCEPTION_STATUS_OPEN, UsageConstants.ACTION_CREATE, operator,
                truncate(exception.getDescription()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, exception.getId(),
                exception.getCompanyId(), operator.getOperatorId());
        return exception.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceException current, ResourceException patch, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<ResourceException>lambdaUpdate()
                .set(ResourceException::getExceptionType, patch.getExceptionType())
                .set(ResourceException::getSeverity, patch.getSeverity())
                .set(ResourceException::getDescription, patch.getDescription())
                .set(ResourceException::getOccurredAt, patch.getOccurredAt())
                .eq(ResourceException::getId, current.getId())
                .eq(ResourceException::getCompanyId, current.getCompanyId())
                .eq(ResourceException::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), UsageConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void assign(ResourceException current, Long assignedTo, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<ResourceException>lambdaUpdate()
                .set(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_ASSIGNED)
                .set(ResourceException::getAssignedTo, assignedTo)
                .eq(ResourceException::getId, current.getId())
                .eq(ResourceException::getCompanyId, current.getCompanyId())
                .eq(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_OPEN));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.EXCEPTION_STATUS_OPEN, UsageConstants.EXCEPTION_STATUS_ASSIGNED,
                UsageConstants.ACTION_ASSIGN, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void process(ResourceException current, OperatorContext operator, String idempotencyKey,
                        String fingerprint) {
        int rows = exceptionMapper.update(null, Wrappers.<ResourceException>lambdaUpdate()
                .set(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_PROCESSING)
                .eq(ResourceException::getId, current.getId())
                .eq(ResourceException::getCompanyId, current.getCompanyId())
                .eq(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_ASSIGNED));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.EXCEPTION_STATUS_ASSIGNED, UsageConstants.EXCEPTION_STATUS_PROCESSING,
                UsageConstants.ACTION_PROCESS, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void resolve(ResourceException current, String resolution, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<ResourceException>lambdaUpdate()
                .set(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_RESOLVED)
                .set(ResourceException::getResolution, resolution)
                .set(ResourceException::getResolvedBy, operator.getOperatorId())
                .set(ResourceException::getResolvedAt, now)
                .eq(ResourceException::getId, current.getId())
                .eq(ResourceException::getCompanyId, current.getCompanyId())
                .eq(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_PROCESSING));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.EXCEPTION_STATUS_PROCESSING, UsageConstants.EXCEPTION_STATUS_RESOLVED,
                UsageConstants.ACTION_RESOLVE, operator, truncate(resolution));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void verify(ResourceException current, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<ResourceException>lambdaUpdate()
                .set(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_CLOSED)
                .set(ResourceException::getVerifiedBy, operator.getOperatorId())
                .set(ResourceException::getVerifiedAt, now)
                .eq(ResourceException::getId, current.getId())
                .eq(ResourceException::getCompanyId, current.getCompanyId())
                .eq(ResourceException::getStatus, UsageConstants.EXCEPTION_STATUS_RESOLVED));
        OptimisticLockUtils.checkUpdated(rows, EXCEPTION_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.EXCEPTION_STATUS_RESOLVED, UsageConstants.EXCEPTION_STATUS_CLOSED,
                UsageConstants.ACTION_VERIFY, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    private static String truncate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() <= UsageConstants.AUDIT_REASON_MAX_LEN
                ? value : value.substring(0, UsageConstants.AUDIT_REASON_MAX_LEN);
    }
}
