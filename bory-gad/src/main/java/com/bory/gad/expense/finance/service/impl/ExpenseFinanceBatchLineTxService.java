package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.domain.StatusLog;
import com.bory.gad.common.support.AuditTrail;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchLineMapper;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 财务交接批次明细写事务：批次行锁串行化明细增删/结果回写，CAS 更新明细与批次汇总，
 * 审计(GAD_EXPENSE_FINANCE_BATCH_LINE / GAD_EXPENSE_FINANCE_BATCH)与幂等记录。
 *
 * <p>批次状态同步口径（明细无 PENDING 时触发）：全部 SUCCESS → SUCCESS；
 * 存在 SUCCESS 且存在 FAILED/REJECTED → PARTIAL_FAILED；全部为 FAILED/REJECTED（无 SUCCESS）→ FAILED。
 */
@Service
public class ExpenseFinanceBatchLineTxService {

    private static final String BIZ_LINE = ExpenseFinanceConstants.BIZ_FINANCE_BATCH_LINE;

    private static final String BIZ_BATCH = ExpenseFinanceConstants.BIZ_FINANCE_BATCH;

    private static final String LABEL_LINE = "交接明细";

    private static final String LABEL_BATCH = "财务交接批次";

    private final ExpenseFinanceBatchLineMapper lineMapper;

    private final ExpenseFinanceBatchMapper batchMapper;

    private final ExpenseBillMapper billMapper;

    private final AuditTrail auditTrail;

    private final IdempotencyGuard idempotencyGuard;

    public ExpenseFinanceBatchLineTxService(ExpenseFinanceBatchLineMapper lineMapper,
                                            ExpenseFinanceBatchMapper batchMapper,
                                            ExpenseBillMapper billMapper,
                                            AuditTrail auditTrail,
                                            IdempotencyGuard idempotencyGuard) {
        this.lineMapper = lineMapper;
        this.batchMapper = batchMapper;
        this.billMapper = billMapper;
        this.auditTrail = auditTrail;
        this.idempotencyGuard = idempotencyGuard;
    }

    /** 新增明细：批次须处于 CREATED/VALIDATING/READY，落库后按有效明细重算批次单据数与金额合计。 */
    @Transactional(rollbackFor = Exception.class)
    public Long add(Long companyId, ExpenseFinanceBatchLine line, String reason,
                    OperatorContext operator, String idempotencyKey, String fingerprint) {
        ExpenseFinanceBatch locked = requireLockedBatch(line.getBatchId(), companyId);
        if (!ExpenseFinanceConstants.isBatchLineMutable(locked.getBatchStatus())) {
            throw new ServiceException("仅 CREATED/VALIDATING/READY 状态的批次允许维护明细");
        }
        LocalDateTime now = LocalDateTime.now();
        List<ExpenseFinanceBatchLine> existing = loadLines(locked.getId());
        line.setId(null);
        line.setBatchId(locked.getId());
        line.setLineStatus(ExpenseFinanceConstants.LINE_STATUS_PENDING);
        line.setExternalDocumentNo(null);
        line.setErrorCode(null);
        line.setErrorMessage(null);
        line.setProcessedAt(null);
        line.setCreatedAt(now);
        line.setUpdatedAt(now);
        try {
            lineMapper.insert(line);
        } catch (DuplicateKeyException ex) {
            throw new ServiceException("该费用单已在本批次明细中");
        }
        List<ExpenseFinanceBatchLine> effective = new ArrayList<>(existing);
        effective.add(line);
        Totals totals = computeTotals(effective);
        updateBatchTotals(locked, totals, now);
        auditTrail.logStatus(locked.getCompanyId(), BIZ_LINE, line.getId(), StatusLog.DIM_BUSINESS,
                null, ExpenseFinanceConstants.LINE_STATUS_PENDING,
                ExpenseFinanceConstants.ACTION_ADD, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_LINE, idempotencyKey, fingerprint, line.getId(),
                locked.getCompanyId(), operator.getOperatorId());
        return line.getId();
    }

    /** 移除明细：批次须处于 CREATED/VALIDATING/READY，仅 PENDING 明细可移除，移除后重算批次汇总。 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long companyId, ExpenseFinanceBatchLine line, String reason,
                       OperatorContext operator, String idempotencyKey, String fingerprint) {
        ExpenseFinanceBatch locked = requireLockedBatch(line.getBatchId(), companyId);
        if (!ExpenseFinanceConstants.isBatchLineMutable(locked.getBatchStatus())) {
            throw new ServiceException("仅 CREATED/VALIDATING/READY 状态的批次允许维护明细");
        }
        if (!ExpenseFinanceConstants.LINE_STATUS_PENDING.equals(line.getLineStatus())) {
            throw new ServiceException("仅 PENDING 状态的明细允许移除：" + line.getLineStatus());
        }
        List<ExpenseFinanceBatchLine> existing = loadLines(locked.getId());
        List<ExpenseFinanceBatchLine> remaining = new ArrayList<>();
        for (ExpenseFinanceBatchLine item : existing) {
            if (!Objects.equals(item.getId(), line.getId())) {
                remaining.add(item);
            }
        }
        int rows = lineMapper.delete(Wrappers.<ExpenseFinanceBatchLine>lambdaQuery()
                .eq(ExpenseFinanceBatchLine::getId, line.getId())
                .eq(ExpenseFinanceBatchLine::getBatchId, locked.getId()));
        OptimisticLockUtils.checkUpdated(rows, LABEL_LINE);
        LocalDateTime now = LocalDateTime.now();
        Totals totals = computeTotals(remaining);
        updateBatchTotals(locked, totals, now);
        auditTrail.logStatus(locked.getCompanyId(), BIZ_LINE, line.getId(), StatusLog.DIM_BUSINESS,
                line.getLineStatus(), null, ExpenseFinanceConstants.ACTION_REMOVE, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        idempotencyGuard.record(BIZ_LINE, idempotencyKey, fingerprint, line.getId(),
                locked.getCompanyId(), operator.getOperatorId());
    }

    /**
     * 明细结果回写：批次须处于 SENDING，按明细状态机 CAS 更新并记录处理时间/错误信息；
     * 当批次内不存在 PENDING 明细时自动同步批次最终状态（全部 SUCCESS→SUCCESS，混合→PARTIAL_FAILED，
     * 无 SUCCESS→FAILED）并写批次结果摘要。
     */
    @Transactional(rollbackFor = Exception.class)
    public ExpenseFinanceBatchLine markResult(Long companyId, ExpenseFinanceBatchLine patch,
                                              String reason, OperatorContext operator,
                                              String idempotencyKey, String fingerprint) {
        ExpenseFinanceBatch lockedBatch = requireLockedBatch(patch.getBatchId(), companyId);
        if (!ExpenseFinanceConstants.BATCH_STATUS_SENDING.equals(lockedBatch.getBatchStatus())) {
            throw new ServiceException("仅 SENDING 状态批次允许回写明细结果");
        }
        ExpenseFinanceBatchLine lockedLine = lineMapper.lockById(patch.getId());
        if (lockedLine == null || !Objects.equals(lockedLine.getBatchId(), lockedBatch.getId())) {
            throw new ServiceException("交接明细不存在");
        }
        String fromStatus = lockedLine.getLineStatus();
        String targetStatus = patch.getLineStatus();
        if (!ExpenseFinanceConstants.canLineTransit(fromStatus, targetStatus)) {
            throw new ServiceException("明细状态不允许从 " + fromStatus + " 流转到 " + targetStatus);
        }
        LocalDateTime now = LocalDateTime.now();
        int rows = lineMapper.update(null, Wrappers.<ExpenseFinanceBatchLine>lambdaUpdate()
                .set(ExpenseFinanceBatchLine::getLineStatus, targetStatus)
                .set(ExpenseFinanceBatchLine::getExternalDocumentNo, patch.getExternalDocumentNo())
                .set(ExpenseFinanceBatchLine::getErrorCode, patch.getErrorCode())
                .set(ExpenseFinanceBatchLine::getErrorMessage, patch.getErrorMessage())
                .set(ExpenseFinanceBatchLine::getProcessedAt, patch.getProcessedAt())
                .set(ExpenseFinanceBatchLine::getUpdatedAt, now)
                .eq(ExpenseFinanceBatchLine::getId, lockedLine.getId())
                .eq(ExpenseFinanceBatchLine::getBatchId, lockedBatch.getId())
                .eq(ExpenseFinanceBatchLine::getLineStatus, fromStatus));
        OptimisticLockUtils.checkUpdated(rows, LABEL_LINE);
        lockedLine.setLineStatus(targetStatus);
        lockedLine.setExternalDocumentNo(patch.getExternalDocumentNo());
        lockedLine.setErrorCode(patch.getErrorCode());
        lockedLine.setErrorMessage(patch.getErrorMessage());
        lockedLine.setProcessedAt(patch.getProcessedAt());
        lockedLine.setUpdatedAt(now);
        auditTrail.logStatus(lockedBatch.getCompanyId(), BIZ_LINE, lockedLine.getId(),
                StatusLog.DIM_BUSINESS, fromStatus, targetStatus,
                ExpenseFinanceConstants.ACTION_RESULT, operator,
                ExpenseFinanceSupport.truncate(reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        syncBatchStatus(lockedBatch, lockedLine, operator, reason, now);
        idempotencyGuard.record(BIZ_LINE, idempotencyKey, fingerprint, lockedLine.getId(),
                lockedBatch.getCompanyId(), operator.getOperatorId());
        return lockedLine;
    }

    private void syncBatchStatus(ExpenseFinanceBatch lockedBatch, ExpenseFinanceBatchLine updatedLine,
                                 OperatorContext operator, String reason, LocalDateTime now) {
        List<ExpenseFinanceBatchLine> effective = new ArrayList<>();
        for (ExpenseFinanceBatchLine item : loadLines(lockedBatch.getId())) {
            effective.add(Objects.equals(item.getId(), updatedLine.getId()) ? updatedLine : item);
        }
        boolean contains = false;
        for (ExpenseFinanceBatchLine item : effective) {
            if (Objects.equals(item.getId(), updatedLine.getId())) {
                contains = true;
                break;
            }
        }
        if (!contains) {
            effective.add(updatedLine);
        }
        int pending = 0;
        int success = 0;
        int failed = 0;
        int rejected = 0;
        for (ExpenseFinanceBatchLine item : effective) {
            String status = item.getLineStatus();
            if (ExpenseFinanceConstants.LINE_STATUS_PENDING.equals(status)) {
                pending++;
            } else if (ExpenseFinanceConstants.LINE_STATUS_SUCCESS.equals(status)) {
                success++;
            } else if (ExpenseFinanceConstants.LINE_STATUS_REJECTED.equals(status)) {
                rejected++;
            } else {
                failed++;
            }
        }
        if (pending > 0) {
            return;
        }
        String targetBatchStatus;
        String errorMessage;
        if (failed + rejected == 0 && success > 0) {
            targetBatchStatus = ExpenseFinanceConstants.BATCH_STATUS_SUCCESS;
            errorMessage = null;
        } else if (success == 0) {
            targetBatchStatus = ExpenseFinanceConstants.BATCH_STATUS_FAILED;
            errorMessage = ExpenseFinanceConstants.BATCH_FAILED_MESSAGE;
        } else {
            targetBatchStatus = ExpenseFinanceConstants.BATCH_STATUS_PARTIAL_FAILED;
            errorMessage = ExpenseFinanceConstants.BATCH_PARTIAL_FAILED_MESSAGE;
        }
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getBatchStatus, targetBatchStatus)
                .set(ExpenseFinanceBatch::getCompletedAt, now)
                .set(ExpenseFinanceBatch::getErrorMessage, errorMessage)
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, lockedBatch.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, lockedBatch.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus, ExpenseFinanceConstants.BATCH_STATUS_SENDING));
        OptimisticLockUtils.checkUpdated(rows, LABEL_BATCH);
        auditTrail.logStatus(lockedBatch.getCompanyId(), BIZ_BATCH, lockedBatch.getId(),
                StatusLog.DIM_BUSINESS, ExpenseFinanceConstants.BATCH_STATUS_SENDING,
                targetBatchStatus, ExpenseFinanceConstants.ACTION_RESULT, operator,
                ExpenseFinanceSupport.truncate("批次明细处理完成，自动同步批次状态：" + reason,
                        ExpenseFinanceConstants.STATUS_LOG_REASON_MAX_LEN));
        lockedBatch.setBatchStatus(targetBatchStatus);
        lockedBatch.setCompletedAt(now);
        lockedBatch.setErrorMessage(errorMessage);
        lockedBatch.setUpdatedAt(now);
    }

    private void updateBatchTotals(ExpenseFinanceBatch locked, Totals totals, LocalDateTime now) {
        int rows = batchMapper.update(null, Wrappers.<ExpenseFinanceBatch>lambdaUpdate()
                .set(ExpenseFinanceBatch::getDocumentCount, totals.documentCount)
                .set(ExpenseFinanceBatch::getTotalNetAmount,
                        ExpenseFinanceSupport.scaled(totals.net))
                .set(ExpenseFinanceBatch::getTotalTaxAmount,
                        ExpenseFinanceSupport.scaled(totals.tax))
                .set(ExpenseFinanceBatch::getTotalGrossAmount,
                        ExpenseFinanceSupport.scaled(totals.gross))
                .set(ExpenseFinanceBatch::getUpdatedAt, now)
                .eq(ExpenseFinanceBatch::getId, locked.getId())
                .eq(ExpenseFinanceBatch::getCompanyId, locked.getCompanyId())
                .eq(ExpenseFinanceBatch::getBatchStatus, locked.getBatchStatus()));
        OptimisticLockUtils.checkUpdated(rows, LABEL_BATCH);
        locked.setDocumentCount(totals.documentCount);
        locked.setTotalNetAmount(ExpenseFinanceSupport.scaled(totals.net));
        locked.setTotalTaxAmount(ExpenseFinanceSupport.scaled(totals.tax));
        locked.setTotalGrossAmount(ExpenseFinanceSupport.scaled(totals.gross));
        locked.setUpdatedAt(now);
    }

    /** 有效明细汇总：净额/税额取费用单快照，含税金额取交接明细金额。 */
    private Totals computeTotals(List<ExpenseFinanceBatchLine> lines) {
        Totals totals = new Totals();
        totals.documentCount = lines.size();
        for (ExpenseFinanceBatchLine item : lines) {
            ExpenseBill bill = billMapper.selectById(item.getExpenseId());
            if (bill == null) {
                throw new ServiceException("费用单不存在或无权访问：" + item.getExpenseId());
            }
            totals.net = totals.net.add(ExpenseFinanceSupport.scaled(bill.getNetAmount()));
            totals.tax = totals.tax.add(ExpenseFinanceSupport.scaled(bill.getTaxAmount()));
            totals.gross = totals.gross.add(ExpenseFinanceSupport.scaled(item.getLineAmount()));
        }
        return totals;
    }

    private List<ExpenseFinanceBatchLine> loadLines(Long batchId) {
        List<ExpenseFinanceBatchLine> lines = lineMapper.selectList(
                Wrappers.<ExpenseFinanceBatchLine>lambdaQuery()
                        .eq(ExpenseFinanceBatchLine::getBatchId, batchId)
                        .orderByAsc(ExpenseFinanceBatchLine::getId));
        return lines == null ? List.of() : lines;
    }

    private ExpenseFinanceBatch requireLockedBatch(Long batchId, Long companyId) {
        ExpenseFinanceBatch locked = batchMapper.lockById(batchId);
        if (locked == null || companyId == null || !companyId.equals(locked.getCompanyId())) {
            throw new ServiceException("交接批次不存在");
        }
        return locked;
    }

    private static final class Totals {
        private int documentCount;
        private BigDecimal net = BigDecimal.ZERO;
        private BigDecimal tax = BigDecimal.ZERO;
        private BigDecimal gross = BigDecimal.ZERO;
    }
}
