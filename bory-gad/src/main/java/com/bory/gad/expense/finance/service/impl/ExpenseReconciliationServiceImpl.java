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
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import com.bory.gad.expense.finance.domain.ExpenseFinanceBatch;
import com.bory.gad.expense.finance.domain.ExpenseReconciliation;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationQuery;
import com.bory.gad.expense.finance.dto.ExpenseReconciliationRequest;
import com.bory.gad.expense.finance.mapper.ExpenseFinanceBatchMapper;
import com.bory.gad.expense.finance.mapper.ExpenseReconciliationMapper;
import com.bory.gad.expense.finance.service.IExpenseReconciliationService;
import com.bory.gad.expense.finance.vo.ExpenseReconciliationVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 财务对账记录编排（gad_expense_reconciliation）：
 * reconciliation_no 仅由 GAD_EXPENSE_RECONCILIATION 发号（前缀 GAD-ERC）拒绝手工指定；
 * 类型 BATCH 必填同公司交接批次ID、PERIOD 必填财务期间、EXPENSE 可选批次与期间；
 * 内外部金额允许带符号且 6 位小数，difference_amount = internal - external 服务端计算；
 * MATCHED 要求差异为 0、DIFFERENT 要求差异非 0；非 MATCHED 及关闭时必须填写差异原因；
 * 状态机 OPEN → CONFIRMED/CLOSED，CONFIRMED → CLOSED（CLOSED 终态），确认/关闭记录处理人与处理时间。
 */
@Service
public class ExpenseReconciliationServiceImpl implements IExpenseReconciliationService {

    private static final String BIZ = ExpenseFinanceConstants.BIZ_RECONCILIATION;

    private final ExpenseReconciliationTxService txService;

    private final ExpenseReconciliationMapper reconciliationMapper;

    private final ExpenseFinanceBatchMapper batchMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseReconciliationServiceImpl(ExpenseReconciliationTxService txService,
                                            ExpenseReconciliationMapper reconciliationMapper,
                                            ExpenseFinanceBatchMapper batchMapper,
                                            IdempotencyGuard idempotencyGuard,
                                            CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.reconciliationMapper = reconciliationMapper;
        this.batchMapper = batchMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseReconciliationVO> page(ExpenseReconciliationQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseFinanceSupport.requireCompany(query.getCompanyId());
        String type = StringUtils.hasText(query.getReconciliationType())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getReconciliationType(),
                        ExpenseFinanceConstants.RECON_TYPES, "对账类型") : null;
        String result = StringUtils.hasText(query.getReconciliationResult())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getReconciliationResult(),
                        ExpenseFinanceConstants.RECON_RESULTS, "对账结果") : null;
        String status = StringUtils.hasText(query.getReconciliationStatus())
                ? ExpenseFinanceSupport.normalizeOptionalOrNull(query.getReconciliationStatus(),
                        ExpenseFinanceConstants.RECON_STATUSES, "对账状态") : null;
        ExpenseFinanceSupport.optionalId(query.getBatchId(), "交接批次ID");
        String period = ExpenseFinanceSupport.textOrNull(query.getAccountingPeriod(),
                ExpenseFinanceConstants.ACCOUNTING_PERIOD_MAX_LEN, "财务期间");
        String currency = ExpenseFinanceSupport.optionalCurrency(query.getCurrencyCode(), "币种");
        long pageNum = ExpenseFinanceSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseFinanceSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseReconciliation>lambdaQuery()
                .eq(ExpenseReconciliation::getCompanyId, companyId)
                .eq(type != null, ExpenseReconciliation::getReconciliationType, type)
                .eq(result != null, ExpenseReconciliation::getReconciliationResult, result)
                .eq(status != null, ExpenseReconciliation::getReconciliationStatus, status)
                .eq(query.getBatchId() != null, ExpenseReconciliation::getBatchId,
                        query.getBatchId())
                .eq(period != null, ExpenseReconciliation::getAccountingPeriod, period)
                .eq(currency != null, ExpenseReconciliation::getCurrencyCode, currency);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseReconciliation::getReconciliationNo, keyword)
                    .or().like(ExpenseReconciliation::getDifferenceReason, keyword));
        }
        wrapper.orderByDesc(ExpenseReconciliation::getCreatedAt)
                .orderByDesc(ExpenseReconciliation::getId);
        Page<ExpenseReconciliation> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseReconciliation> source = reconciliationMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseReconciliationVO> resultPage = new Page<>(source.getCurrent(),
                source.getSize(), source.getTotal());
        List<ExpenseReconciliation> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        resultPage.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return resultPage;
    }

    @Override
    public ExpenseReconciliationVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        Long reconId = ValueFormats.requireId(id, "对账记录ID");
        return toVO(requireAccessible(resolvedCompanyId, reconId));
    }

    @Override
    public String create(ExpenseReconciliationRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        if (StringUtils.hasText(request.getReconciliationNo())) {
            throw new ServiceException("对账编号由系统生成，不允许手工指定");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseFinanceSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseFinanceSupport.reasonOrDefault(request.getReason(),
                ExpenseFinanceConstants.DEFAULT_RECON_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String type = ExpenseFinanceSupport.normalizeRequired(request.getReconciliationType(),
                ExpenseFinanceConstants.RECON_TYPES, "对账类型");
        Long batchId = ExpenseFinanceSupport.optionalId(request.getBatchId(), "交接批次ID");
        String period = ExpenseFinanceSupport.textOrNull(request.getAccountingPeriod(),
                ExpenseFinanceConstants.ACCOUNTING_PERIOD_MAX_LEN, "财务期间");
        if (ExpenseFinanceConstants.RECON_TYPE_BATCH.equals(type)) {
            if (batchId == null) {
                throw new ServiceException("BATCH 类型对账必须指定交接批次ID");
            }
        } else if (ExpenseFinanceConstants.RECON_TYPE_PERIOD.equals(type)) {
            if (period == null) {
                throw new ServiceException("PERIOD 类型对账必须指定财务期间");
            }
        }
        ExpenseFinanceBatch batch = null;
        if (batchId != null) {
            batch = batchMapper.selectById(batchId);
            if (batch == null || !companyId.equals(batch.getCompanyId())) {
                throw new ServiceException("交接批次不存在或无权访问");
            }
        }
        String currency = ExpenseFinanceSupport.requireCurrency(request.getCurrencyCode(), "币种");
        if (batch != null && !currency.equals(
                ExpenseFinanceSupport.upperOrNull(batch.getCurrencyCode()))) {
            throw new ServiceException("对账币种必须与交接批次币种一致");
        }
        BigDecimal internal = ExpenseFinanceSupport.requireSignedAmount(
                request.getInternalAmount(), "GAD金额");
        BigDecimal external = ExpenseFinanceSupport.requireSignedAmount(
                request.getExternalAmount(), "财务系统金额");
        BigDecimal difference = ExpenseFinanceSupport.scaled(internal.subtract(external));
        String result = ExpenseFinanceSupport.normalizeRequired(
                request.getReconciliationResult(), ExpenseFinanceConstants.RECON_RESULTS, "对账结果");
        if (ExpenseFinanceConstants.RECON_RESULT_MATCHED.equals(result)
                && difference.compareTo(BigDecimal.ZERO) != 0) {
            throw new ServiceException("对账结果为 MATCHED 时差异金额必须为 0");
        }
        if (ExpenseFinanceConstants.RECON_RESULT_DIFFERENT.equals(result)
                && difference.compareTo(BigDecimal.ZERO) == 0) {
            throw new ServiceException("对账结果为 DIFFERENT 时差异金额不能为 0");
        }
        String differenceReason = ExpenseFinanceSupport.textOrNull(request.getDifferenceReason(),
                ExpenseFinanceConstants.DIFFERENCE_REASON_MAX_LEN, "差异原因");
        if (!ExpenseFinanceConstants.RECON_RESULT_MATCHED.equals(result)
                && differenceReason == null) {
            throw new ServiceException("非 MATCHED 对账记录必须填写差异原因");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CREATE,
                ExpenseFinanceSupport.str(companyId),
                type,
                ExpenseFinanceSupport.str(batchId),
                period,
                ExpenseFinanceSupport.decimal(internal),
                ExpenseFinanceSupport.decimal(external),
                ExpenseFinanceSupport.decimal(difference),
                currency,
                result,
                differenceReason,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseReconciliation recon = new ExpenseReconciliation();
        recon.setCompanyId(companyId);
        recon.setReconciliationType(type);
        recon.setBatchId(batchId);
        recon.setAccountingPeriod(period);
        recon.setInternalAmount(internal);
        recon.setExternalAmount(external);
        recon.setDifferenceAmount(difference);
        recon.setCurrencyCode(currency);
        recon.setReconciliationResult(result);
        recon.setDifferenceReason(differenceReason);
        return String.valueOf(txService.create(recon, reason, operator, key, fingerprint));
    }

    @Override
    public ExpenseReconciliationVO confirm(Long companyId, Long id, String rawDifferenceReason,
                                           String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long reconId = ValueFormats.requireId(id, "对账记录ID");
        String patchReason = ExpenseFinanceSupport.textOrNull(rawDifferenceReason,
                ExpenseFinanceConstants.DIFFERENCE_REASON_MAX_LEN, "差异原因");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_RECON_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CONFIRM,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(reconId),
                patchReason,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseReconciliation current = requireAccessible(resolvedCompanyId, reconId);
        if (!ExpenseFinanceConstants.RECON_STATUS_OPEN.equals(current.getReconciliationStatus())) {
            throw new ServiceException("仅 OPEN 状态对账记录允许确认："
                    + current.getReconciliationStatus());
        }
        String finalReason = patchReason != null ? patchReason : current.getDifferenceReason();
        if (!ExpenseFinanceConstants.RECON_RESULT_MATCHED
                .equals(current.getReconciliationResult())
                && (finalReason == null || finalReason.trim().isEmpty())) {
            throw new ServiceException("非 MATCHED 对账记录必须填写差异原因");
        }
        ExpenseReconciliation updated = txService.confirm(current, patchReason, reason, operator,
                key, fingerprint);
        return toVO(updated);
    }

    @Override
    public ExpenseReconciliationVO close(Long companyId, Long id, String rawDifferenceReason,
                                         String rawReason, String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseFinanceSupport.requireCompany(companyId);
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long reconId = ValueFormats.requireId(id, "对账记录ID");
        String patchReason = ExpenseFinanceSupport.textOrNull(rawDifferenceReason,
                ExpenseFinanceConstants.DIFFERENCE_REASON_MAX_LEN, "差异原因");
        String reason = ExpenseFinanceSupport.reasonOrDefault(rawReason,
                ExpenseFinanceConstants.DEFAULT_RECON_CLOSE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseFinanceConstants.ACTION_CLOSE,
                ExpenseFinanceSupport.str(resolvedCompanyId),
                ExpenseFinanceSupport.str(reconId),
                patchReason,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return toVO(requireAccessible(resolvedCompanyId, replayed));
        }
        ExpenseReconciliation current = requireAccessible(resolvedCompanyId, reconId);
        if (!ExpenseFinanceConstants.canReconTransit(current.getReconciliationStatus(),
                ExpenseFinanceConstants.RECON_STATUS_CLOSED)) {
            throw new ServiceException("当前对账状态不允许关闭："
                    + current.getReconciliationStatus());
        }
        String finalReason = patchReason != null ? patchReason : current.getDifferenceReason();
        if (finalReason == null || finalReason.trim().isEmpty()) {
            throw new ServiceException("关闭对账记录必须填写差异原因");
        }
        ExpenseReconciliation updated = txService.close(current, patchReason, reason, operator,
                key, fingerprint);
        return toVO(updated);
    }

    private ExpenseReconciliation requireAccessible(Long companyId, Long reconId) {
        ExpenseReconciliation recon = reconciliationMapper.selectById(reconId);
        if (recon == null || companyId == null || !companyId.equals(recon.getCompanyId())) {
            throw new ServiceException("对账记录不存在");
        }
        return recon;
    }

    private ExpenseReconciliationVO toVO(ExpenseReconciliation recon) {
        ExpenseReconciliationVO vo = new ExpenseReconciliationVO();
        vo.setId(ExpenseFinanceSupport.id(recon.getId()));
        vo.setCompanyId(ExpenseFinanceSupport.id(recon.getCompanyId()));
        vo.setReconciliationNo(recon.getReconciliationNo());
        vo.setReconciliationType(recon.getReconciliationType());
        vo.setBatchId(ExpenseFinanceSupport.id(recon.getBatchId()));
        vo.setAccountingPeriod(recon.getAccountingPeriod());
        vo.setInternalAmount(ExpenseFinanceSupport.decimal(recon.getInternalAmount()));
        vo.setExternalAmount(ExpenseFinanceSupport.decimal(recon.getExternalAmount()));
        vo.setDifferenceAmount(ExpenseFinanceSupport.decimal(recon.getDifferenceAmount()));
        vo.setCurrencyCode(recon.getCurrencyCode());
        vo.setReconciliationResult(recon.getReconciliationResult());
        vo.setReconciliationStatus(recon.getReconciliationStatus());
        vo.setDifferenceReason(recon.getDifferenceReason());
        vo.setHandledBy(ExpenseFinanceSupport.id(recon.getHandledBy()));
        vo.setHandledAt(ExpenseFinanceSupport.dateTime(recon.getHandledAt()));
        vo.setCreatedAt(ExpenseFinanceSupport.dateTime(recon.getCreatedAt()));
        return vo;
    }
}
