package com.bory.gad.expense.finance.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import com.bory.gad.expense.bill.domain.ExpenseBill;
import com.bory.gad.expense.bill.mapper.ExpenseBillMapper;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatchLine;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchLineResultRequest;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchLineMapper;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import com.bory.gad.expense.finance.service.IExpenseFinanceBatchLineService;
import com.bory.gad.expense.finance.vo.ExpenseFinanceBatchLineVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 财务交接批次明细编排（gad_expense_finance_batch_line）：
 * (batch_id, expense_id) 唯一；仅批次处于 CREATED/VALIDATING/READY 时可新增/移除明细（PENDING 可移除）；
 * 费用单须同公司且状态为 CONFIRMED/POSTED/CLOSED，币种与批次一致，交接金额等于费用单含税金额，
 * 且不得已存在于其他未作废/未整批失败的批次（防止重复交接）；
 * 明细状态机 PENDING → SUCCESS/FAILED/REJECTED，FAILED → PENDING/SUCCESS/REJECTED（重试），
 * SUCCESS/REJECTED 终态；明细变动/结果回写后同步刷新批次单据数、金额合计与最终状态。
 */
@Service
public class ExpenseFinanceBatchLineServiceImpl implements IExpenseFinanceBatchLineService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FINANCE_BATCH_LINE;

    private final ExpenseFinanceBatchLineTxService txService;

    private final ExpenseFinanceBatchLineMapper lineMapper;

    private final ExpenseFinanceBatchMapper batchMapper;

    private final ExpenseBillMapper billMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseFinanceBatchLineServiceImpl(ExpenseFinanceBatchLineTxService txService,
                                              ExpenseFinanceBatchLineMapper lineMapper,
                                              ExpenseFinanceBatchMapper batchMapper,
                                              ExpenseBillMapper billMapper,
                                              IdempotencyGuard idempotencyGuard,
                                              CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.lineMapper = lineMapper;
        this.batchMapper = batchMapper;
        this.billMapper = billMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseFinanceBatchLineVO> page(ExpenseFinanceBatchLineQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseFinanceSupport.requireCompany(query.getCompanyId());
        Long batchId = ValueFormats.requireId(query.getBatchId(), "交接批次ID");
        requireAccessibleBatch(companyId, batchId);
        ExpenseFinanceSupport.optionalId(query.getExpenseId(), "费用单ID");
        String lineStatus = StringUtils.hasText(query.getLineStatus())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getLineStatus(),
                        ExpenseFinanceConstants.LINE_STATUSES, "明细状态") : null;
        long pageNum = ExpenseFinanceSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseFinanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseFinanceBatchLine>lambdaQuery()
                .eq(ExpenseFinanceBatchLine::getBatchId, batchId)
                .eq(query.getExpenseId() != null, ExpenseFinanceBatchLine::getExpenseId,
                        query.getExpenseId())
                .eq(lineStatus != null, ExpenseFinanceBatchLine::getLineStatus, lineStatus);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseFinanceBatchLine::getExpenseNoSnapshot, keyword)
                    .or().like(ExpenseFinanceBatchLine::getExternalDocumentNo, keyword));
        }
        wrapper.orderByAsc(ExpenseFinanceBatchLine::getId);
        Page<ExpenseFinanceBatchLine> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseFinanceBatchLine> source = lineMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseFinanceBatchLineVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseFinanceBatchLine> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseFinanceBatchLineVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        Long lineId = ValueFormats.requireId(id, "交接明细ID");
        return toVO(requireAccessibleLine(resolvedCompanyId, lineId));
    }

    @Override
    public String add(ExpenseFinanceBatchLineRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long batchId = ValueFormats.requireId(request.getBatchId(), "交接批次ID");
        Long expenseId = ValueFormats.requireId(request.getExpenseId(), "费用单ID");
        BigDecimal lineAmount = ExpenseFinanceSupport.requirePositiveAmount(
                request.getLineAmount(), "交接金额");
        String currency = ExpenseFinanceSupport.requireCurrency(request.getCurrencyCode(), "币种");
        String providedSnapshot = ExpenseFinanceSupport.trimToNull(request.getExpenseNoSnapshot());
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_LINE_ADD_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_ADD,
                ExpenseFinanceSupport.str(companyId),
                ExpenseFinanceSupport.str(batchId),
                ExpenseFinanceSupport.str(expenseId),
                providedSnapshot,
                ExpenseFinanceSupport.decimal(lineAmount),
                currency,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseFinanceBatch batch = requireAccessibleBatch(companyId, batchId);
        if (!ExpenseFinanceConstants.isBatchLineMutable(batch.getBatchStatus())) {
            throw new ServiceException("仅 CREATED/VALIDATING/READY 状态的批次允许维护明细");
        }
        ExpenseBill bill = billMapper.selectById(expenseId);
        if (bill == null || !companyId.equals(bill.getCompanyId())) {
            throw new ServiceException("费用单不存在或无权访问");
        }
        if (!ExpenseBillConstants.isAdjustableBillStatus(bill.getExpenseStatus())) {
            throw new ServiceException("费用单状态不允许交接：" + bill.getExpenseNo());
        }
        String batchCurrency = ExpenseFinanceSupport.upperOrNull(batch.getCurrencyCode());
        String billCurrency = ExpenseFinanceSupport.upperOrNull(bill.getCurrencyCode());
        if (!currency.equals(batchCurrency)) {
            throw new ServiceException("明细币种必须与交接批次币种一致");
        }
        if (!currency.equals(billCurrency)) {
            throw new ServiceException("费用单币种与交接批次币种不一致");
        }
        if (lineAmount.compareTo(ExpenseFinanceSupport.scaled(bill.getGrossAmount())) != 0) {
            throw new ServiceException("交接金额必须等于费用单含税金额");
        }
        String billNo = ExpenseFinanceSupport.trimToNull(bill.getExpenseNo());
        if (billNo == null) {
            throw new ServiceException("费用单号快照不能为空");
        }
        String snapshot = ExpenseFinanceSupport.textOrNull(request.getExpenseNoSnapshot(),
                ExpenseFinanceConstants.EXPENSE_NO_SNAPSHOT_MAX_LEN, "费用单号快照");
        if (snapshot != null && !snapshot.equals(billNo)) {
            throw new ServiceException("费用单号快照与费用单不一致");
        }
        Long dup = lineMapper.selectCount(Wrappers.<ExpenseFinanceBatchLine>lambdaQuery()
                .eq(ExpenseFinanceBatchLine::getBatchId, batchId)
                .eq(ExpenseFinanceBatchLine::getExpenseId, expenseId));
        if (dup != null && dup > 0L) {
            throw new ServiceException("该费用单已在本批次明细中");
        }
        long activeCount = lineMapper.countByExpenseInActiveBatches(companyId, expenseId);
        if (activeCount > 0L) {
            throw new ServiceException("该费用单已存在未作废/未失败的交接批次，不能重复交接");
        }
        ExpenseFinanceBatchLine line = new ExpenseFinanceBatchLine();
        line.setBatchId(batchId);
        line.setExpenseId(expenseId);
        line.setExpenseNoSnapshot(billNo);
        line.setLineAmount(lineAmount);
        line.setCurrencyCode(currency);
        return String.valueOf(txService.add(companyId, line, reason, operator, key, fingerprint));
    }

    @Override
    public void remove(Long companyId, Long id, String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "交接明细ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_LINE_REMOVE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_REMOVE,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(lineId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseFinanceBatchLine line = requireAccessibleLine(resolvedCompanyId, lineId);
        ExpenseFinanceBatch batch = requireAccessibleBatch(resolvedCompanyId, line.getBatchId());
        if (!ExpenseFinanceConstants.isBatchLineMutable(batch.getBatchStatus())) {
            throw new ServiceException("仅 CREATED/VALIDATING/READY 状态的批次允许维护明细");
        }
        if (!ExpenseFinanceConstants.LINE_STATUS_PENDING.equals(line.getLineStatus())) {
            throw new ServiceException("仅 PENDING 状态的明细允许移除：" + line.getLineStatus());
        }
        txService.remove(resolvedCompanyId, line, reason, operator, key, fingerprint);
    }

    @Override
    public ExpenseFinanceBatchLineVO markResult(Long companyId, Long id,
                                                ExpenseFinanceBatchLineResultRequest request,
                                                String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long lineId = ValueFormats.requireId(id, "交接明细ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String targetStatus = ExpenseFinanceSupport.normalizeRequired(request.getLineStatus(),
                ExpenseFinanceConstants.LINE_STATUSES, "明细结果状态");
        String externalDocumentNo = ExpenseFinanceSupport.textOrNull(
                request.getExternalDocumentNo(),
                ExpenseFinanceConstants.EXTERNAL_DOCUMENT_NO_MAX_LEN, "财务系统单据号");
        String errorCode = ExpenseFinanceSupport.textOrNull(request.getErrorCode(),
                ExpenseFinanceConstants.ERROR_CODE_MAX_LEN, "错误代码");
        String errorMessage = ExpenseFinanceSupport.textOrNull(request.getErrorMessage(),
                ExpenseFinanceConstants.ERROR_MESSAGE_MAX_LEN, "错误说明");
        LocalDateTime processedAt = ExpenseFinanceSupport.parseDateTimeOrNull(
                request.getProcessedAt(), "处理时间");
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_LINE_RESULT_REASON);
        LocalDateTime now = LocalDateTime.now();
        if (ExpenseFinanceConstants.LINE_STATUS_SUCCESS.equals(targetStatus)) {
            if (externalDocumentNo == null) {
                throw new ServiceException("SUCCESS 状态必须填写财务系统单据号");
            }
            errorCode = null;
            errorMessage = null;
            processedAt = processedAt != null ? processedAt : now;
        } else if (ExpenseFinanceConstants.LINE_STATUS_PENDING.equals(targetStatus)) {
            externalDocumentNo = null;
            errorCode = null;
            errorMessage = null;
            processedAt = null;
        } else {
            if (errorMessage == null) {
                throw new ServiceException("FAILED/REJECTED 状态必须填写错误说明");
            }
            processedAt = processedAt != null ? processedAt : now;
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_RESULT,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(lineId),
                targetStatus,
                externalDocumentNo,
                errorCode,
                errorMessage,
                ExpenseFinanceSupport.str(processedAt),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessibleLine(resolvedCompanyId, replayed));
        }
        ExpenseFinanceBatchLine currentLine = requireAccessibleLine(resolvedCompanyId, lineId);
        ExpenseFinanceBatch batch = requireAccessibleBatch(resolvedCompanyId,
                currentLine.getBatchId());
        if (!ExpenseFinanceConstants.BATCH_STATUS_SENDING.equals(batch.getBatchStatus())) {
            throw new ServiceException("仅 SENDING 状态批次允许回写明细结果");
        }
        if (!ExpenseFinanceConstants.canLineTransit(currentLine.getLineStatus(), targetStatus)) {
            throw new ServiceException("明细状态不允许从 " + currentLine.getLineStatus()
                    + " 流转到 " + targetStatus);
        }
        ExpenseFinanceBatchLine patch = new ExpenseFinanceBatchLine();
        patch.setId(lineId);
        patch.setBatchId(currentLine.getBatchId());
        patch.setLineStatus(targetStatus);
        patch.setExternalDocumentNo(externalDocumentNo);
        patch.setErrorCode(errorCode);
        patch.setErrorMessage(errorMessage);
        patch.setProcessedAt(processedAt);
        ExpenseFinanceBatchLine updated = txService.markResult(resolvedCompanyId, patch, reason,
                operator, key, fingerprint);
        return toVO(updated);
    }

    private ExpenseFinanceBatch requireAccessibleBatch(Long companyId, Long batchId) {
        ExpenseFinanceBatch batch = batchMapper.selectById(batchId);
        if (batch == null || companyId == null || !companyId.equals(batch.getCompanyId())) {
            throw new ServiceException("交接批次不存在");
        }
        return batch;
    }

    private ExpenseFinanceBatchLine requireAccessibleLine(Long companyId, Long lineId) {
        ExpenseFinanceBatchLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("交接明细不存在");
        }
        ExpenseFinanceBatch batch = batchMapper.selectById(line.getBatchId());
        if (batch == null || companyId == null || !companyId.equals(batch.getCompanyId())) {
            throw new ServiceException("交接明细不存在");
        }
        return line;
    }

    private ExpenseFinanceBatchLineVO toVO(ExpenseFinanceBatchLine line) {
        ExpenseFinanceBatchLineVO vo = new ExpenseFinanceBatchLineVO();
        vo.setId(ExpenseFinanceSupport.id(line.getId()));
        vo.setBatchId(ExpenseFinanceSupport.id(line.getBatchId()));
        vo.setExpenseId(ExpenseFinanceSupport.id(line.getExpenseId()));
        vo.setExpenseNoSnapshot(line.getExpenseNoSnapshot());
        vo.setLineAmount(ExpenseFinanceSupport.decimal(line.getLineAmount()));
        vo.setCurrencyCode(line.getCurrencyCode());
        vo.setExternalDocumentNo(line.getExternalDocumentNo());
        vo.setLineStatus(line.getLineStatus());
        vo.setErrorCode(line.getErrorCode());
        vo.setErrorMessage(line.getErrorMessage());
        vo.setProcessedAt(ExpenseFinanceSupport.dateTime(line.getProcessedAt()));
        vo.setCreatedAt(ExpenseFinanceSupport.dateTime(line.getCreatedAt()));
        vo.setUpdatedAt(ExpenseFinanceSupport.dateTime(line.getUpdatedAt()));
        return vo;
    }
}
