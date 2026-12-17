package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.BusinessNumberGenerator;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseException;
import com.bory.gad.expense.finance.mapper.ExpenseExceptionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 行政费用异常记录写事务：发号(GAD_EXPENSE_EXCEPTION → GAD-EEX)、行锁 + CAS 状态流转、
 * 审计(GAD_EXPENSE_EXCEPTION)与幂等记录；无物理删除。
 *
 * <p>状态机：OPEN →(handle) PROCESSING；PROCESSING →(resolve) RESOLVED / IGNORED；
 * RESOLVED →(close) CLOSED；IGNORED、CLOSED 为终态。resolve 必填处理结果并记录 resolved_by/resolved_at。
 */
@Service
public class ExpenseExceptionTxService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_EXCEPTION;

    private static final String LABEL = "异常记录";

    private final ExpenseExceptionMapper exceptionMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    private final BusinessNumberGenerator numberGenerator;

    public ExpenseExceptionTxService(ExpenseExceptionMapper exceptionMapper,
                                     AuditTrail auditTrail,
                                     IdempotencyGuard idempotencyGuard,
                                     BusinessNumberGenerator numberGenerator) {
        this.exceptionMapper = exceptionMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
        this.numberGenerator = numberGenerator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ExpenseException exception, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        exception.setId(null);
        exception.setExceptionNo(numberGenerator.next(
                ExpenseFinanceConstants.NUMBER_EXCEPTION, null));
        exception.setExceptionStatus(ExpenseFinanceConstants.EXCEPTION_STATUS_OPEN);
        exception.setResolution(null);
        exception.setResolvedBy(null);
        exception.setResolvedAt(null);
        exception.setCreatedAt(now);
        exception.setUpdatedAt(now);
        try {
            exceptionMapper.insert(exception);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("异常编号已存在");
        }
        auditTrail.logStatus(exception.getCompanyId(), BIZ, exception.getId(),
                StatusLog.DIM_BUSINESS, null, ExpenseFinanceConstants.EXCEPTION_STATUS_OPEN,
                ExpenseFinanceConstants.ACTION_CREATE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, exception.getId(),
                exception.getCompanyId(), operator.getOperatorId());
        return exception.getId();
    }

    /** 开始处理：OPEN → PROCESSING，可指定/变更处理责任人。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseException handle(ExpenseException current, Long assignedEmployeeId,
                                   String reason, OperatorContext operator,
                                   String idempotencyKey, String fingerprint) {
        ExpenseException locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getExceptionStatus();
        if (!ExpenseFinanceConstants.canExceptionTransit(fromStatus,
                ExpenseFinanceConstants.EXCEPTION_STATUS_PROCESSING)) {
            throw new ServiceException("当前异常状态不允许开始处理：" + fromStatus);
        }
        Long finalAssignee = assignedEmployeeId != null
                ? assignedEmployeeId : locked.getAssignedEmployeeId();
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<ExpenseException>lambdaUpdate()
                .set(ExpenseException::getExceptionStatus,
                        ExpenseFinanceConstants.EXCEPTION_STATUS_PROCESSING)
                .set(ExpenseException::getAssignedEmployeeId, finalAssignee)
                .set(ExpenseException::getUpdatedAt, now)
                .eq(ExpenseException::getId, locked.getId())
                .eq(ExpenseException::getCompanyId, locked.getCompanyId())
                .eq(ExpenseException::getExceptionStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.EXCEPTION_STATUS_PROCESSING,
                ExpenseFinanceConstants.ACTION_HANDLE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setExceptionStatus(ExpenseFinanceConstants.EXCEPTION_STATUS_PROCESSING);
        locked.setAssignedEmployeeId(finalAssignee);
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /** 解决/忽略：PROCESSING → RESOLVED/IGNORED，必填处理结果并记录处理人与处理时间。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseException resolve(ExpenseException current, String targetStatus,
                                    String resolution, String reason, OperatorContext operator,
                                    String idempotencyKey, String fingerprint) {
        ExpenseException locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getExceptionStatus();
        if (!ExpenseFinanceConstants.EXCEPTION_RESOLVE_TARGETS.contains(targetStatus)) {
            throw new ServiceException("异常处理目标状态不正确：" + targetStatus);
        }
        if (!ExpenseFinanceConstants.canExceptionTransit(fromStatus, targetStatus)) {
            throw new ServiceException("异常状态不允许从 " + fromStatus + " 流转到 " + targetStatus);
        }
        if (resolution == null || resolution.trim().isEmpty()) {
            throw new ServiceException("处理结果不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<ExpenseException>lambdaUpdate()
                .set(ExpenseException::getExceptionStatus, targetStatus)
                .set(ExpenseException::getResolution, resolution)
                .set(ExpenseException::getResolvedBy, operator.getOperatorId())
                .set(ExpenseException::getResolvedAt, now)
                .set(ExpenseException::getUpdatedAt, now)
                .eq(ExpenseException::getId, locked.getId())
                .eq(ExpenseException::getCompanyId, locked.getCompanyId())
                .eq(ExpenseException::getExceptionStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, targetStatus, ExpenseFinanceConstants.ACTION_RESOLVE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setExceptionStatus(targetStatus);
        locked.setResolution(resolution);
        locked.setResolvedBy(operator.getOperatorId());
        locked.setResolvedAt(now);
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    /** 关闭：仅 RESOLVED → CLOSED 终态，要求已存在处理结果与处理人。 */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseException close(ExpenseException current, String reason,
                                  OperatorContext operator, String idempotencyKey,
                                  String fingerprint) {
        ExpenseException locked = requireLocked(current.getId(), current.getCompanyId());
        String fromStatus = locked.getExceptionStatus();
        if (!ExpenseFinanceConstants.canExceptionTransit(fromStatus,
                ExpenseFinanceConstants.EXCEPTION_STATUS_CLOSED)) {
            throw new ServiceException("仅 RESOLVED 状态异常记录允许关闭：" + fromStatus);
        }
        if (locked.getResolution() == null || locked.getResolution().trim().isEmpty()
                || locked.getResolvedBy() == null) {
            throw new ServiceException("异常记录缺少处理结果或处理人，无法关闭");
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = exceptionMapper.update(null, Wrappers.<ExpenseException>lambdaUpdate()
                .set(ExpenseException::getExceptionStatus,
                        ExpenseFinanceConstants.EXCEPTION_STATUS_CLOSED)
                .set(ExpenseException::getUpdatedAt, now)
                .eq(ExpenseException::getId, locked.getId())
                .eq(ExpenseException::getCompanyId, locked.getCompanyId())
                .eq(ExpenseException::getExceptionStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL);
        auditTrail.logStatus(locked.getCompanyId(), BIZ, locked.getId(), StatusLog.DIM_BUSINESS,
                fromStatus, ExpenseFinanceConstants.EXCEPTION_STATUS_CLOSED,
                ExpenseFinanceConstants.ACTION_CLOSE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        locked.setExceptionStatus(ExpenseFinanceConstants.EXCEPTION_STATUS_CLOSED);
        locked.setUpdatedAt(now);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, locked.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return locked;
    }

    private ExpenseException requireLocked(Long id, Long companyId) {
        ExpenseException locked = exceptionMapper.lockById(id);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("异常记录不存在");
        }
        return locked;
    }
}
