package com.bory.gad.resource.usage.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.resource.archive.domain.ResourceArchive;
import com.bory.gad.resource.archive.mapper.ResourceArchiveMapper;
import com.bory.gad.resource.usage.constants.UsageConstants;
import com.bory.gad.resource.usage.domain.ResourceLoan;
import com.bory.gad.resource.usage.domain.ResourceLoanLine;
import com.bory.gad.resource.usage.mapper.ResourceLoanLineMapper;
import com.bory.gad.resource.usage.mapper.ResourceLoanMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 办公资源借写事务：借用单、明细、归还回写资源状态、审计与幂等键同事务；
 * 任意 CAS 失败、唯一键冲突或资源状态不可借出整体回滚并释放幂等键。
 */
@Service
public class ResourceLoanTxService {

    static final String BIZ = UsageConstants.BIZ_LOAN;

    private static final String LOAN_LABEL = "GAD资源借用单";

    private static final String LINE_LABEL = "GAD资源借用明细";

    private static final String ARCHIVE_LABEL = "GAD办公资源档案";

    private final ResourceLoanMapper loanMapper;

    private final ResourceLoanLineMapper lineMapper;

    private final ResourceArchiveMapper archiveMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ResourceLoanTxService(ResourceLoanMapper loanMapper, ResourceLoanLineMapper lineMapper,
                                 ResourceArchiveMapper archiveMapper, AuditTrail auditTrail,
                                 IdempotencyGuard idempotencyGuard) {
        this.loanMapper = loanMapper;
        this.lineMapper = lineMapper;
        this.archiveMapper = archiveMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    // ------------------------------------------------------------ 创建 / 修改

    @Transactional(rollbackFor = Exception.class)
    public Long create(ResourceLoan loan, List<ResourceLoanLine> lines, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        loan.setStatus(UsageConstants.LOAN_STATUS_DRAFT);
        loan.setBorrowerId(operator.getOperatorId());
        loan.setCreatedAt(now);
        try {
            loanMapper.insert(loan);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("借用单号已存在");
        }
        if (lines != null) {
            for (ResourceLoanLine line : lines) {
                line.setId(null);
                line.setLoanId(loan.getId());
                line.setReturnedQty(BigDecimal.ZERO);
                line.setLineStatus(UsageConstants.LOAN_LINE_STATUS_PENDING);
                line.setCreatedAt(now);
                line.setUpdatedAt(now);
                lineMapper.insert(line);
            }
        }
        auditTrail.logStatus(loan.getCompanyId(), BIZ, loan.getId(), StatusLog.DIM_BUSINESS,
                null, UsageConstants.LOAN_STATUS_DRAFT, UsageConstants.ACTION_CREATE, operator,
                truncate(loan.getLoanPurpose()));
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, loan.getId(),
                loan.getCompanyId(), operator.getOperatorId());
        return loan.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(ResourceLoan current, ResourceLoan patch, List<ResourceLoanLine> lines,
                       boolean replaceLines, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = loanMapper.update(null, Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getBorrowerDeptId, patch.getBorrowerDeptId())
                .set(ResourceLoan::getLoanPurpose, patch.getLoanPurpose())
                .set(ResourceLoan::getExpectedReturnAt, patch.getExpectedReturnAt())
                .set(ResourceLoan::getRemark, patch.getRemark())
                .set(ResourceLoan::getRuleVersion, patch.getRuleVersion())
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        if (replaceLines) {
            lineMapper.delete(Wrappers.<ResourceLoanLine>lambdaQuery()
                    .eq(ResourceLoanLine::getLoanId, current.getId()));
            if (lines != null) {
                for (ResourceLoanLine line : lines) {
                    line.setId(null);
                    line.setLoanId(current.getId());
                    line.setReturnedQty(BigDecimal.ZERO);
                    line.setLineStatus(UsageConstants.LOAN_LINE_STATUS_PENDING);
                    line.setCreatedAt(now);
                    line.setUpdatedAt(now);
                    lineMapper.insert(line);
                }
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), current.getStatus(), UsageConstants.ACTION_UPDATE, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    // ------------------------------------------------------------ 状态流转

    @Transactional(rollbackFor = Exception.class)
    public void submit(ResourceLoan current, OperatorContext operator, String idempotencyKey,
                       String fingerprint) {
        int rows = loanMapper.update(null, Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_SUBMITTED)
                .set(ResourceLoan::getSubmittedAt, LocalDateTime.now())
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_DRAFT));
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.LOAN_STATUS_DRAFT, UsageConstants.LOAN_STATUS_SUBMITTED,
                UsageConstants.ACTION_SUBMIT, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 借出确认：SUBMITTED 直接进入 BORROWED（跳过 CONFIRMED，借用单无需中间已确认态）；
     * 明细全部置 BORROWED，对应资源档案状态回写 BORROWED。
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(ResourceLoan current, List<ResourceLoanLine> lines,
                        List<ResourceArchive> resources, OperatorContext operator,
                        String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = loanMapper.update(null, Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_BORROWED)
                .set(ResourceLoan::getConfirmedBy, operator.getOperatorId())
                .set(ResourceLoan::getConfirmedAt, now)
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        for (int i = 0; i < lines.size(); i++) {
            ResourceLoanLine line = lines.get(i);
            ResourceArchive resource = resources.get(i);
            int lineRows = lineMapper.update(null, Wrappers.<ResourceLoanLine>lambdaUpdate()
                    .set(ResourceLoanLine::getLineStatus, UsageConstants.LOAN_LINE_STATUS_BORROWED)
                    .set(ResourceLoanLine::getUpdatedAt, now)
                    .eq(ResourceLoanLine::getId, line.getId())
                    .eq(ResourceLoanLine::getLoanId, current.getId()));
            OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            int resourceRows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                    .set(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_BORROWED)
                    .set(ResourceArchive::getUpdatedAt, now)
                    .eq(ResourceArchive::getId, resource.getId())
                    .eq(ResourceArchive::getCompanyId, current.getCompanyId()));
            OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.LOAN_STATUS_SUBMITTED, UsageConstants.LOAN_STATUS_BORROWED,
                UsageConstants.ACTION_CONFIRM, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(ResourceLoan current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = loanMapper.update(null, Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_REJECTED)
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_SUBMITTED));
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        String auditReason = truncate(reason);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                UsageConstants.LOAN_STATUS_SUBMITTED, UsageConstants.LOAN_STATUS_REJECTED,
                UsageConstants.ACTION_REJECT, operator, auditReason);
        auditTrail.logReview(current.getCompanyId(), BIZ, current.getId(), current.getLoanNo(),
                UsageConstants.ACTION_REJECT, UsageConstants.LOAN_STATUS_SUBMITTED,
                UsageConstants.LOAN_STATUS_REJECTED, operator, auditReason, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 归还验收：更新借用单状态（全部归还 RETURNED / 部分归还 PARTIAL_RETURN）、
     * 更新归还明细（已归还数量/行状态/归还后状况），全部归还的明细对应资源档案状态回写 AVAILABLE。
     */
    @Transactional(rollbackFor = Exception.class)
    public void returnLines(ResourceLoan current, List<ResourceLoanLine> lineUpdates,
                            List<Long> releaseResourceIds, boolean allReturned,
                            OperatorContext operator, String idempotencyKey, String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        String targetStatus = allReturned
                ? UsageConstants.LOAN_STATUS_RETURNED : UsageConstants.LOAN_STATUS_PARTIAL_RETURN;
        var loanWrapper = Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getStatus, targetStatus)
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, current.getStatus());
        if (allReturned) {
            loanWrapper.set(ResourceLoan::getActualReturnAt, now)
                    .set(ResourceLoan::getReturnConfirmedBy, operator.getOperatorId())
                    .set(ResourceLoan::getReturnConfirmedAt, now);
        }
        int rows = loanMapper.update(null, loanWrapper);
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        if (lineUpdates != null) {
            for (ResourceLoanLine update : lineUpdates) {
                var lineWrapper = Wrappers.<ResourceLoanLine>lambdaUpdate()
                        .set(ResourceLoanLine::getReturnedQty, update.getReturnedQty())
                        .set(ResourceLoanLine::getLineStatus, update.getLineStatus())
                        .set(ResourceLoanLine::getUpdatedAt, now)
                        .eq(ResourceLoanLine::getId, update.getId())
                        .eq(ResourceLoanLine::getLoanId, current.getId());
                if (update.getConditionAfter() != null) {
                    lineWrapper.set(ResourceLoanLine::getConditionAfter, update.getConditionAfter());
                }
                int lineRows = lineMapper.update(null, lineWrapper);
                OptimisticLockUtils.checkUpdated(lineRows, LINE_LABEL);
            }
        }
        if (releaseResourceIds != null) {
            for (Long resourceId : releaseResourceIds) {
                int resourceRows = archiveMapper.update(null, Wrappers.<ResourceArchive>lambdaUpdate()
                        .set(ResourceArchive::getStatus, UsageConstants.RESOURCE_STATUS_AVAILABLE)
                        .set(ResourceArchive::getUpdatedAt, now)
                        .eq(ResourceArchive::getId, resourceId)
                        .eq(ResourceArchive::getCompanyId, current.getCompanyId()));
                OptimisticLockUtils.checkUpdated(resourceRows, ARCHIVE_LABEL);
            }
        }
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), targetStatus, UsageConstants.ACTION_RETURN, operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void overdue(ResourceLoan current, OperatorContext operator, String idempotencyKey,
                        String fingerprint) {
        LocalDateTime now = LocalDateTime.now();
        int rows = loanMapper.update(null, Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_OVERDUE)
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        lineMapper.update(null, Wrappers.<ResourceLoanLine>lambdaUpdate()
                .set(ResourceLoanLine::getLineStatus, UsageConstants.LOAN_LINE_STATUS_OVERDUE)
                .set(ResourceLoanLine::getUpdatedAt, now)
                .eq(ResourceLoanLine::getLoanId, current.getId())
                .in(ResourceLoanLine::getLineStatus, UsageConstants.LOAN_LINE_ACTIVE_STATUSES));
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), UsageConstants.LOAN_STATUS_OVERDUE, UsageConstants.ACTION_OVERDUE,
                operator, null);
        idempotencyGuard.record(BIZ, idempotencyKey, fingerprint, current.getId(),
                current.getCompanyId(), operator.getOperatorId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(ResourceLoan current, String reason, OperatorContext operator,
                       String idempotencyKey, String fingerprint) {
        int rows = loanMapper.update(null, Wrappers.<ResourceLoan>lambdaUpdate()
                .set(ResourceLoan::getStatus, UsageConstants.LOAN_STATUS_CANCELLED)
                .eq(ResourceLoan::getId, current.getId())
                .eq(ResourceLoan::getCompanyId, current.getCompanyId())
                .eq(ResourceLoan::getStatus, current.getStatus()));
        OptimisticLockUtils.checkUpdated(rows, LOAN_LABEL);
        auditTrail.logStatus(current.getCompanyId(), BIZ, current.getId(), StatusLog.DIM_BUSINESS,
                current.getStatus(), UsageConstants.LOAN_STATUS_CANCELLED, UsageConstants.ACTION_CANCEL,
                operator, truncate(reason));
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
