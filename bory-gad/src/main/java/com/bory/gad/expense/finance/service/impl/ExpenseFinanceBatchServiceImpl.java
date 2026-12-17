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
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchQuery;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchRequest;
import com.bory.gad.expense.finance.dto.ExpenseFinanceBatchResultRequest;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchLineMapper;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import com.bory.gad.expense.finance.service.IExpenseFinanceBatchService;
import com.bory.gad.expense.finance.vo.ExpenseFinanceBatchVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 财务交接批次编排（gad_expense_finance_batch）：
 * batch_no 仅由 GAD_EXPENSE_FINANCE_BATCH 发号（前缀 GAD-EFB）拒绝手工指定；
 * 批次号公司内唯一；batch_date/accounting_period/currency_code 必填；金额非负 6 位小数且 gross = net + tax；
 * 单据数与金额合计由明细维护同步刷新，校验时与明细/费用单一致性复核；
 * 状态机 CREATED → VALIDATING → READY → SENDING → SUCCESS/PARTIAL_FAILED/FAILED，
 * FAILED/PARTIAL_FAILED 可重试回到 SENDING（复用 external_batch_id，不重复生成财务单据），
 * CREATED/VALIDATING/READY 可取消为 CANCELLED，SUCCESS/CANCELLED 终态；无物理删除。
 */
@Service
public class ExpenseFinanceBatchServiceImpl implements IExpenseFinanceBatchService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_FINANCE_BATCH;

    private final ExpenseFinanceBatchTxService txService;

    private final ExpenseFinanceBatchMapper batchMapper;

    private final ExpenseFinanceBatchLineMapper lineMapper;

    private final ExpenseBillMapper billMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseFinanceBatchServiceImpl(ExpenseFinanceBatchTxService txService,
                                          ExpenseFinanceBatchMapper batchMapper,
                                          ExpenseFinanceBatchLineMapper lineMapper,
                                          ExpenseBillMapper billMapper,
                                          IdempotencyGuard idempotencyGuard,
                                          CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.batchMapper = batchMapper;
        this.lineMapper = lineMapper;
        this.billMapper = billMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseFinanceBatchVO> page(ExpenseFinanceBatchQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseFinanceSupport.requireCompany(query.getCompanyId());
        String status = StringUtils.hasText(query.getBatchStatus())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getBatchStatus(),
                        ExpenseFinanceConstants.BATCH_STATUSES, "批次状态") : null;
        String period = ExpenseFinanceSupport.textOrNull(query.getAccountingPeriod(),
                ExpenseFinanceConstants.ACCOUNTING_PERIOD_MAX_LEN, "财务期间");
        String currency = ExpenseFinanceSupport.optionalCurrency(query.getCurrencyCode(), "币种");
        if (query.getBatchDateFrom() != null && query.getBatchDateTo() != null
                && query.getBatchDateFrom().isAfter(query.getBatchDateTo())) {
            throw new ServiceException("交接日期起始不能晚于结束日期");
        }
        long pageNum = ExpenseFinanceSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseFinanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseFinanceBatch>lambdaQuery()
                .eq(ExpenseFinanceBatch::getCompanyId, companyId)
                .eq(status != null, ExpenseFinanceBatch::getBatchStatus, status)
                .eq(period != null, ExpenseFinanceBatch::getAccountingPeriod, period)
                .eq(currency != null, ExpenseFinanceBatch::getCurrencyCode, currency)
                .ge(query.getBatchDateFrom() != null, ExpenseFinanceBatch::getBatchDate,
                        query.getBatchDateFrom())
                .le(query.getBatchDateTo() != null, ExpenseFinanceBatch::getBatchDate,
                        query.getBatchDateTo());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseFinanceBatch::getBatchNo, keyword)
                    .or().like(ExpenseFinanceBatch::getExternalBatchId, keyword));
        }
        wrapper.orderByDesc(ExpenseFinanceBatch::getCreatedAt)
                .orderByDesc(ExpenseFinanceBatch::getId);
        Page<ExpenseFinanceBatch> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseFinanceBatch> source = batchMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseFinanceBatchVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseFinanceBatch> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseFinanceBatchVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        Long batchId = ValueFormats.requireId(id, "交接批次ID");
        return toVO(requireAccessible(resolvedCompanyId, batchId));
    }

    @Override
    public String create(ExpenseFinanceBatchRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getBatchNo())) {
            throw new ServiceException("交接批次号由系统生成，不允许手工指定");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_BATCH_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        BatchAmounts amounts = resolveAmounts(request);
        LocalDate batchDate = requireBatchDate(request.getBatchDate());
        String period = requirePeriod(request.getAccountingPeriod());
        String currency = ExpenseFinanceSupport.requireCurrency(request.getCurrencyCode(), "交接币种");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CREATE,
                ExpenseFinanceSupport.str(companyId),
                ExpenseFinanceSupport.date(batchDate),
                period,
                currency,
                ExpenseFinanceSupport.decimal(amounts.net),
                ExpenseFinanceSupport.decimal(amounts.tax),
                ExpenseFinanceSupport.decimal(amounts.gross),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseFinanceBatch batch = new ExpenseFinanceBatch();
        batch.setCompanyId(companyId);
        batch.setBatchDate(batchDate);
        batch.setAccountingPeriod(period);
        batch.setCurrencyCode(currency);
        batch.setTotalNetAmount(amounts.net);
        batch.setTotalTaxAmount(amounts.tax);
        batch.setTotalGrossAmount(amounts.gross);
        return String.valueOf(txService.create(batch, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseFinanceBatchRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getBatchNo())) {
            throw new ServiceException("交接批次号由系统生成，不允许手工指定");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long batchId = ValueFormats.requireId(id, "交接批次ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_BATCH_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        BatchAmounts amounts = resolveAmounts(request);
        LocalDate batchDate = requireBatchDate(request.getBatchDate());
        String period = requirePeriod(request.getAccountingPeriod());
        String currency = ExpenseFinanceSupport.requireCurrency(request.getCurrencyCode(), "交接币种");
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_UPDATE,
                ExpenseFinanceSupport.str(companyId),
                ExpenseFinanceSupport.str(batchId),
                ExpenseFinanceSupport.date(batchDate),
                period,
                currency,
                ExpenseFinanceSupport.decimal(amounts.net),
                ExpenseFinanceSupport.decimal(amounts.tax),
                ExpenseFinanceSupport.decimal(amounts.gross),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseFinanceBatch current = requireAccessible(companyId, batchId);
        if (!ExpenseFinanceConstants.BATCH_STATUS_CREATED.equals(current.getBatchStatus())) {
            throw new ServiceException("仅 CREATED 状态批次允许修改，当前状态："
                    + current.getBatchStatus());
        }
        Long count = lineMapper.selectCount(Wrappers.<ExpenseFinanceBatchLine>lambdaQuery()
                .eq(ExpenseFinanceBatchLine::getBatchId, batchId));
        long lineCount = count == null ? 0L : count;
        if (lineCount > 0L) {
            if (!currency.equals(current.getCurrencyCode())) {
                throw new ServiceException("批次已有明细，不允许修改币种");
            }
            if (ExpenseFinanceSupport.scaled(amounts.net)
                    .compareTo(ExpenseFinanceSupport.scaled(current.getTotalNetAmount())) != 0
                    || ExpenseFinanceSupport.scaled(amounts.tax)
                    .compareTo(ExpenseFinanceSupport.scaled(current.getTotalTaxAmount())) != 0
                    || ExpenseFinanceSupport.scaled(amounts.gross)
                    .compareTo(ExpenseFinanceSupport.scaled(current.getTotalGrossAmount())) != 0) {
                throw new ServiceException("批次已有明细，请通过增删明细更新金额合计，不允许手工修改");
            }
        }
        ExpenseFinanceBatch patch = new ExpenseFinanceBatch();
        patch.setBatchDate(batchDate);
        patch.setAccountingPeriod(period);
        patch.setCurrencyCode(currency);
        patch.setTotalNetAmount(amounts.net);
        patch.setTotalTaxAmount(amounts.tax);
        patch.setTotalGrossAmount(amounts.gross);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public ExpenseFinanceBatchVO validate(Long companyId, Long id, String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "交接批次ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_BATCH_VALIDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_VALIDATE,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(batchId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseFinanceBatch current = requireAccessible(resolvedCompanyId, batchId);
        String status = current.getBatchStatus();
        if (!ExpenseFinanceConstants.BATCH_STATUS_CREATED.equals(status)
                && !ExpenseFinanceConstants.BATCH_STATUS_VALIDATING.equals(status)) {
            throw new ServiceException("当前批次状态不允许校验：" + status);
        }
        List<ExpenseFinanceBatchLine> lines = loadLines(batchId);
        if (lines.isEmpty()) {
            throw new ServiceException("交接批次至少需要 1 条明细才能校验");
        }
        String currency = ExpenseFinanceSupport.requireCurrency(current.getCurrencyCode(), "交接币种");
        BigDecimal sumNet = BigDecimal.ZERO;
        BigDecimal sumTax = BigDecimal.ZERO;
        BigDecimal sumGross = BigDecimal.ZERO;
        for (ExpenseFinanceBatchLine line : lines) {
            if (!ExpenseFinanceConstants.LINE_STATUS_PENDING.equals(line.getLineStatus())) {
                throw new ServiceException("仅 PENDING 明细允许校验，存在状态："
                        + line.getLineStatus());
            }
            if (!currency.equals(ExpenseFinanceSupport.upperOrNull(line.getCurrencyCode()))) {
                throw new ServiceException("明细币种必须与批次币种一致");
            }
            if (!StringUtils.hasText(line.getExpenseNoSnapshot())) {
                throw new ServiceException("明细费用单号快照不能为空");
            }
            if (line.getLineAmount() == null || line.getLineAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("明细交接金额必须大于 0");
            }
            ExpenseBill bill = billMapper.selectById(line.getExpenseId());
            if (bill == null || !resolvedCompanyId.equals(bill.getCompanyId())) {
                throw new ServiceException("费用单不存在或无权访问：" + line.getExpenseId());
            }
            if (!ExpenseBillConstants.isAdjustableBillStatus(bill.getExpenseStatus())) {
                throw new ServiceException("费用单状态不允许交接：" + bill.getExpenseNo());
            }
            if (!currency.equals(ExpenseFinanceSupport.upperOrNull(bill.getCurrencyCode()))) {
                throw new ServiceException("费用单币种与批次币种不一致：" + bill.getExpenseNo());
            }
            if (ExpenseFinanceSupport.scaled(line.getLineAmount())
                    .compareTo(ExpenseFinanceSupport.scaled(bill.getGrossAmount())) != 0) {
                throw new ServiceException("明细交接金额与费用单含税金额不一致：" + bill.getExpenseNo());
            }
            sumNet = sumNet.add(ExpenseFinanceSupport.scaled(bill.getNetAmount()));
            sumTax = sumTax.add(ExpenseFinanceSupport.scaled(bill.getTaxAmount()));
            sumGross = sumGross.add(ExpenseFinanceSupport.scaled(line.getLineAmount()));
        }
        ExpenseFinanceSupport.assertAmountBalance(current.getTotalNetAmount(),
                current.getTotalTaxAmount(), current.getTotalGrossAmount(), "交接批次");
        ExpenseFinanceSupport.assertAmountBalance(sumNet, sumTax, sumGross, "交接批次明细");
        int documentCount = current.getDocumentCount() == null ? 0 : current.getDocumentCount();
        if (documentCount != lines.size()) {
            throw new ServiceException("交接批次单据数量与明细数量不一致，请刷新批次后重试");
        }
        if (ExpenseFinanceSupport.scaled(current.getTotalNetAmount()).compareTo(sumNet) != 0
                || ExpenseFinanceSupport.scaled(current.getTotalTaxAmount()).compareTo(sumTax) != 0
                || ExpenseFinanceSupport.scaled(current.getTotalGrossAmount()).compareTo(sumGross) != 0) {
            throw new ServiceException("交接批次金额合计与明细不一致，请刷新批次后重试");
        }
        ExpenseFinanceBatch updated = txService.validate(current, reason, operator, key, fingerprint);
        return toVO(updated);
    }

    @Override
    public ExpenseFinanceBatchVO send(Long companyId, Long id, String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "交接批次ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_BATCH_SEND_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_SEND,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(batchId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseFinanceBatch current = requireAccessible(resolvedCompanyId, batchId);
        if (!ExpenseFinanceConstants.BATCH_SENDABLE_STATUSES.contains(current.getBatchStatus())) {
            throw new ServiceException("当前批次状态不允许发送：" + current.getBatchStatus());
        }
        ExpenseFinanceBatch updated = txService.send(current, reason, operator, key, fingerprint);
        return toVO(updated);
    }

    @Override
    public ExpenseFinanceBatchVO markResult(Long companyId, Long id,
                                            ExpenseFinanceBatchResultRequest request,
                                            String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "交接批次ID");
        String key = idempotencyGuard.requireKey(rawKey);
        String targetStatus = ExpenseFinanceSupport.normalizeRequired(request.getBatchStatus(),
                ExpenseFinanceConstants.BATCH_RESULT_STATUSES, "批次结果状态");
        String reqExternalBatchId = ExpenseFinanceSupport.textOrNull(request.getExternalBatchId(),
                ExpenseFinanceConstants.EXTERNAL_BATCH_ID_MAX_LEN, "外部批次ID");
        String externalResult = ExpenseFinanceSupport.normalizeJsonOrNull(request.getExternalResult(),
                ExpenseFinanceConstants.EXTERNAL_RESULT_MAX_LEN, "财务接口返回摘要");
        String errorMessage;
        if (ExpenseFinanceConstants.BATCH_STATUS_SUCCESS.equals(targetStatus)) {
            errorMessage = null;
        } else {
            errorMessage = ExpenseFinanceSupport.requireText(request.getErrorMessage(),
                    "错误信息", ExpenseFinanceConstants.ERROR_MESSAGE_MAX_LEN);
        }
        LocalDateTime completedAt = ExpenseFinanceSupport.parseDateTimeOrNull(
                request.getCompletedAt(), "完成时间");
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_BATCH_RESULT_REASON);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_RESULT,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(batchId),
                targetStatus,
                reqExternalBatchId,
                externalResult,
                errorMessage,
                ExpenseFinanceSupport.str(completedAt),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseFinanceBatch current = requireAccessible(resolvedCompanyId, batchId);
        if (!ExpenseFinanceConstants.BATCH_STATUS_SENDING.equals(current.getBatchStatus())) {
            throw new ServiceException("仅 SENDING 状态批次允许回写结果："
                    + current.getBatchStatus());
        }
        String existingExternalId = ExpenseFinanceSupport.trimToNull(current.getExternalBatchId());
        String finalExternalId;
        if (existingExternalId != null) {
            if (reqExternalBatchId != null && !reqExternalBatchId.equals(existingExternalId)) {
                throw new ServiceException("外部批次ID与已发送批次不一致，重试必须复用原外部批次ID");
            }
            finalExternalId = existingExternalId;
        } else if (reqExternalBatchId != null) {
            finalExternalId = reqExternalBatchId;
        } else {
            finalExternalId = ExpenseFinanceSupport.truncate(
                    ExpenseFinanceConstants.EXTERNAL_BATCH_ID_PREFIX + current.getBatchNo(),
                    ExpenseFinanceConstants.EXTERNAL_BATCH_ID_MAX_LEN);
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime finalCompletedAt = completedAt != null ? completedAt : now;
        ExpenseFinanceSupport.assertNotBefore(finalCompletedAt, current.getSentAt(),
                "完成时间不能早于发送时间");
        ExpenseFinanceBatch patch = new ExpenseFinanceBatch();
        patch.setBatchStatus(targetStatus);
        patch.setExternalBatchId(finalExternalId);
        patch.setExternalResult(externalResult);
        patch.setErrorMessage(errorMessage);
        patch.setCompletedAt(finalCompletedAt);
        ExpenseFinanceBatch updated = txService.markResult(current, patch, reason, operator,
                key, fingerprint);
        return toVO(updated);
    }

    @Override
    public ExpenseFinanceBatchVO cancel(Long companyId, Long id, String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long batchId = ValueFormats.requireId(id, "交接批次ID");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_BATCH_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CANCEL,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(batchId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseFinanceBatch current = requireAccessible(resolvedCompanyId, batchId);
        if (!ExpenseFinanceConstants.isBatchLineMutable(current.getBatchStatus())) {
            throw new ServiceException("当前批次状态不允许取消：" + current.getBatchStatus());
        }
        ExpenseFinanceBatch updated = txService.cancel(current, reason, operator, key, fingerprint);
        return toVO(updated);
    }

    private BatchAmounts resolveAmounts(ExpenseFinanceBatchRequest request) {
        BigDecimal net = request.getTotalNetAmount() == null
                ? ExpenseFinanceSupport.ZERO
                : ExpenseFinanceSupport.requireNonNegativeAmount(
                        request.getTotalNetAmount(), "未税金额");
        BigDecimal tax = request.getTotalTaxAmount() == null
                ? ExpenseFinanceSupport.ZERO
                : ExpenseFinanceSupport.requireNonNegativeAmount(
                        request.getTotalTaxAmount(), "税额");
        BigDecimal gross = request.getTotalGrossAmount() == null
                ? ExpenseFinanceSupport.ZERO
                : ExpenseFinanceSupport.requireNonNegativeAmount(
                        request.getTotalGrossAmount(), "含税金额");
        ExpenseFinanceSupport.assertAmountBalance(net, tax, gross, "交接批次");
        BatchAmounts amounts = new BatchAmounts();
        amounts.net = ExpenseFinanceSupport.scaled(net);
        amounts.tax = ExpenseFinanceSupport.scaled(tax);
        amounts.gross = ExpenseFinanceSupport.scaled(gross);
        return amounts;
    }

    private LocalDate requireBatchDate(LocalDate batchDate) {
        if (batchDate == null) {
            throw new ServiceException("交接日期不能为空");
        }
        return batchDate;
    }

    private String requirePeriod(String value) {
        return ExpenseFinanceSupport.requireText(value, "财务期间",
                ExpenseFinanceConstants.ACCOUNTING_PERIOD_MAX_LEN);
    }

    private List<ExpenseFinanceBatchLine> loadLines(Long batchId) {
        List<ExpenseFinanceBatchLine> lines = lineMapper.selectList(
                Wrappers.<ExpenseFinanceBatchLine>lambdaQuery()
                        .eq(ExpenseFinanceBatchLine::getBatchId, batchId)
                        .orderByAsc(ExpenseFinanceBatchLine::getId));
        return lines == null ? List.of() : lines;
    }

    private ExpenseFinanceBatch requireAccessible(Long companyId, Long batchId) {
        ExpenseFinanceBatch batch = batchMapper.selectById(batchId);
        if (batch == null || companyId == null || !companyId.equals(batch.getCompanyId())) {
            throw new ServiceException("交接批次不存在");
        }
        return batch;
    }

    private ExpenseFinanceBatchVO toVO(ExpenseFinanceBatch batch) {
        ExpenseFinanceBatchVO vo = new ExpenseFinanceBatchVO();
        vo.setId(ExpenseFinanceSupport.id(batch.getId()));
        vo.setCompanyId(ExpenseFinanceSupport.id(batch.getCompanyId()));
        vo.setBatchNo(batch.getBatchNo());
        vo.setBatchDate(ExpenseFinanceSupport.date(batch.getBatchDate()));
        vo.setAccountingPeriod(batch.getAccountingPeriod());
        vo.setCurrencyCode(batch.getCurrencyCode());
        vo.setDocumentCount(batch.getDocumentCount());
        vo.setTotalNetAmount(ExpenseFinanceSupport.decimal(batch.getTotalNetAmount()));
        vo.setTotalTaxAmount(ExpenseFinanceSupport.decimal(batch.getTotalTaxAmount()));
        vo.setTotalGrossAmount(ExpenseFinanceSupport.decimal(batch.getTotalGrossAmount()));
        vo.setBatchStatus(batch.getBatchStatus());
        vo.setExternalBatchId(batch.getExternalBatchId());
        vo.setExternalResult(batch.getExternalResult());
        vo.setSentAt(ExpenseFinanceSupport.dateTime(batch.getSentAt()));
        vo.setCompletedAt(ExpenseFinanceSupport.dateTime(batch.getCompletedAt()));
        vo.setErrorMessage(batch.getErrorMessage());
        vo.setCreatedBy(ExpenseFinanceSupport.id(batch.getCreatedBy()));
        vo.setCreatedAt(ExpenseFinanceSupport.dateTime(batch.getCreatedAt()));
        vo.setUpdatedAt(ExpenseFinanceSupport.dateTime(batch.getUpdatedAt()));
        return vo;
    }

    private static final class BatchAmounts {
        private BigDecimal net;
        private BigDecimal tax;
        private BigDecimal gross;
    }
}
