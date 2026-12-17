package com.bory.gad.expense.budget.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetTransaction;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionCreateRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetTransactionQuery;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetTransactionMapper;
import com.bory.gad.expense.budget.service.IExpenseBudgetTransactionService;
import com.bory.gad.expense.budget.vo.ExpenseBudgetTransactionVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 预算流水编排（gad_expense_budget_transaction）：transaction_no 由系统按 GAD_EXPENSE_BUDGET_TRANSACTION 生成；
 * idempotencyKey 必填且 (company_id, idempotency_key) 唯一：重复提交同业务内容返回原流水 ID，异内容拒绝；
 * 流水仅允许登记至 ACTIVE/FROZEN 预算且币种一致；余额原子更新与并发防超支在 ExpenseBudgetTransactionTxService 内完成。
 */
@Service
public class ExpenseBudgetTransactionServiceImpl implements IExpenseBudgetTransactionService {

    private final ExpenseBudgetTransactionTxService txService;

    private final ExpenseBudgetTransactionMapper transactionMapper;

    private final ExpenseBudgetMapper budgetMapper;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseBudgetTransactionServiceImpl(ExpenseBudgetTransactionTxService txService,
                                               ExpenseBudgetTransactionMapper transactionMapper,
                                               ExpenseBudgetMapper budgetMapper,
                                               CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.transactionMapper = transactionMapper;
        this.budgetMapper = budgetMapper;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseBudgetTransactionVO> page(ExpenseBudgetTransactionQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBudgetSupport.requireCompany(query.getCompanyId());
        ExpenseBudgetSupport.optionalId(query.getBudgetId(), "预算ID");
        ExpenseBudgetSupport.optionalId(query.getSourceBusinessId(), "来源业务ID");
        String transactionType = StringUtils.hasText(query.getTransactionType())
                ? ExpenseBudgetSupport.normalizeOptionalOrNull(query.getTransactionType(),
                        ExpenseBudgetConstants.TRANSACTION_TYPES, "流水类型") : null;
        String sourceBusinessType = StringUtils.hasText(query.getSourceBusinessType())
                ? query.getSourceBusinessType().trim().toUpperCase() : null;
        LocalDate dateFrom = query.getTransactionDateFrom();
        LocalDate dateTo = query.getTransactionDateTo();
        if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
            throw new ServiceException("流水开始日期不能晚于结束日期");
        }
        long pageNum = ExpenseBudgetSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBudgetSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseBudgetTransaction>lambdaQuery()
                .eq(ExpenseBudgetTransaction::getCompanyId, companyId)
                .eq(query.getBudgetId() != null,
                        ExpenseBudgetTransaction::getBudgetId, query.getBudgetId())
                .eq(transactionType != null,
                        ExpenseBudgetTransaction::getTransactionType, transactionType)
                .eq(sourceBusinessType != null,
                        ExpenseBudgetTransaction::getSourceBusinessType, sourceBusinessType)
                .eq(query.getSourceBusinessId() != null,
                        ExpenseBudgetTransaction::getSourceBusinessId, query.getSourceBusinessId())
                .ge(dateFrom != null, ExpenseBudgetTransaction::getTransactionDate,
                        dateFrom == null ? null : dateFrom.atStartOfDay())
                .lt(dateTo != null, ExpenseBudgetTransaction::getTransactionDate,
                        dateTo == null ? null : dateTo.plusDays(1).atStartOfDay());
        if (StringUtils.hasText(query.getKeyword())) {
            wrapper.like(ExpenseBudgetTransaction::getTransactionNo, query.getKeyword().trim());
        }
        wrapper.orderByDesc(ExpenseBudgetTransaction::getTransactionDate)
                .orderByDesc(ExpenseBudgetTransaction::getId);
        Page<ExpenseBudgetTransaction> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseBudgetTransaction> source = transactionMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseBudgetTransactionVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseBudgetTransaction> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseBudgetTransactionVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBudgetSupport.requireCompany(companyId);
        Long transactionId = ValueFormats.requireId(id, "预算流水ID");
        return toVO(requireAccessible(resolvedCompanyId, transactionId));
    }

    @Override
    public String create(ExpenseBudgetTransactionCreateRequest request, String headerKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBudgetSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        if (ExpenseBudgetSupport.trimToNull(request.getTransactionNo()) != null) {
            throw new ServiceException("预算流水编号由系统生成，不允许手工指定");
        }
        String key = ExpenseBudgetSupport.requireIdempotencyKey(request.getIdempotencyKey());
        String headerTrimmed = ExpenseBudgetSupport.trimToNull(headerKey);
        if (headerTrimmed != null && !headerTrimmed.equals(key)) {
            throw new ServiceException("请求头 Idempotency-Key 与请求体 idempotencyKey 不一致");
        }
        String type = ExpenseBudgetSupport.normalizeRequired(request.getTransactionType(),
                ExpenseBudgetConstants.TRANSACTION_TYPES, "流水类型");
        String sourceBusinessType = ExpenseBudgetSupport.upperOrNull(
                ExpenseBudgetSupport.requireText(request.getSourceBusinessType(), "来源业务类型",
                        ExpenseBudgetConstants.SOURCE_BUSINESS_TYPE_MAX_LEN));
        Long sourceBusinessId = ValueFormats.requireId(request.getSourceBusinessId(), "来源业务ID");
        Long sourceLineId = ExpenseBudgetSupport.optionalId(request.getSourceLineId(), "来源明细ID");
        BigDecimal amount = ExpenseBudgetSupport.requirePositiveAmount(
                request.getTransactionAmount(), "流水金额");
        String currency = ExpenseBudgetSupport.requireCurrency(request.getCurrencyCode(), "币种");
        LocalDateTime transactionDate = request.getTransactionDate();
        if (transactionDate == null) {
            throw new ServiceException("流水发生时间不能为空");
        }
        String remark = ExpenseBudgetSupport.textOrNull(request.getRemark(),
                ExpenseBudgetConstants.REMARK_MAX_LEN, "备注");
        Long budgetId = ValueFormats.requireId(request.getBudgetId(), "预算ID");

        ExpenseBudgetTransaction existing = transactionMapper
                .selectByCompanyAndIdempotencyKey(companyId, key);
        if (existing != null) {
            if (matchesExisting(existing, companyId, budgetId, type, sourceBusinessType,
                    sourceBusinessId, sourceLineId, amount, currency, transactionDate, remark)) {
                return String.valueOf(existing.getId());
            }
            throw new ServiceException("同一幂等键已用于不同的预算流水请求，请更换 idempotencyKey 后重试");
        }

        ExpenseBudget budget = budgetMapper.selectById(budgetId);
        if (budget == null || !companyId.equals(budget.getCompanyId())) {
            throw new ServiceException("行政费用预算不存在");
        }
        if (!ExpenseBudgetConstants.isTransactionAllowedStatus(budget.getBudgetStatus())) {
            throw new ServiceException("预算当前状态不允许登记流水（仅 ACTIVE/FROZEN 可登记）："
                    + budget.getBudgetStatus());
        }
        if (!Objects.equals(currency, ExpenseBudgetSupport.upperOrNull(budget.getCurrencyCode()))) {
            throw new ServiceException("流水币种与预算币种不一致");
        }

        ExpenseBudgetTransaction transaction = new ExpenseBudgetTransaction();
        transaction.setCompanyId(companyId);
        transaction.setBudgetId(budgetId);
        transaction.setTransactionType(type);
        transaction.setSourceBusinessType(sourceBusinessType);
        transaction.setSourceBusinessId(sourceBusinessId);
        transaction.setSourceLineId(sourceLineId);
        transaction.setTransactionAmount(amount);
        transaction.setCurrencyCode(currency);
        transaction.setTransactionDate(transactionDate);
        transaction.setIdempotencyKey(key);
        transaction.setRemark(remark);
        return String.valueOf(txService.create(transaction, operator));
    }

    private ExpenseBudgetTransaction requireAccessible(Long companyId, Long transactionId) {
        ExpenseBudgetTransaction transaction = transactionMapper.selectById(transactionId);
        if (transaction == null || !companyId.equals(transaction.getCompanyId())) {
            throw new ServiceException("预算流水不存在");
        }
        return transaction;
    }

    private static boolean matchesExisting(ExpenseBudgetTransaction existing, Long companyId,
                                           Long budgetId, String type, String sourceBusinessType,
                                           Long sourceBusinessId, Long sourceLineId,
                                           BigDecimal amount, String currency,
                                           LocalDateTime transactionDate, String remark) {
        return Objects.equals(existing.getCompanyId(), companyId)
                && Objects.equals(existing.getBudgetId(), budgetId)
                && Objects.equals(existing.getTransactionType(), type)
                && Objects.equals(existing.getSourceBusinessType(), sourceBusinessType)
                && Objects.equals(existing.getSourceBusinessId(), sourceBusinessId)
                && Objects.equals(existing.getSourceLineId(), sourceLineId)
                && ExpenseBudgetSupport.scaled(existing.getTransactionAmount()).compareTo(amount) == 0
                && Objects.equals(existing.getCurrencyCode(), currency)
                && sameSecond(existing.getTransactionDate(), transactionDate)
                && Objects.equals(ExpenseBudgetSupport.stripWarning(existing.getRemark()), remark);
    }

    private static boolean sameSecond(LocalDateTime left, LocalDateTime right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.truncatedTo(ChronoUnit.SECONDS).equals(right.truncatedTo(ChronoUnit.SECONDS));
    }

    private ExpenseBudgetTransactionVO toVO(ExpenseBudgetTransaction transaction) {
        ExpenseBudgetTransactionVO vo = new ExpenseBudgetTransactionVO();
        vo.setId(ValueFormats.id(transaction.getId()));
        vo.setCompanyId(ValueFormats.id(transaction.getCompanyId()));
        vo.setBudgetId(ValueFormats.id(transaction.getBudgetId()));
        vo.setTransactionNo(transaction.getTransactionNo());
        vo.setTransactionType(transaction.getTransactionType());
        vo.setSourceBusinessType(transaction.getSourceBusinessType());
        vo.setSourceBusinessId(ValueFormats.id(transaction.getSourceBusinessId()));
        vo.setSourceLineId(ValueFormats.id(transaction.getSourceLineId()));
        vo.setTransactionAmount(ExpenseBudgetSupport.decimal(transaction.getTransactionAmount()));
        vo.setCurrencyCode(transaction.getCurrencyCode());
        vo.setTransactionDate(ExpenseBudgetSupport.dateTime(transaction.getTransactionDate()));
        vo.setIdempotencyKey(transaction.getIdempotencyKey());
        vo.setRemark(transaction.getRemark());
        vo.setCreatedAt(ExpenseBudgetSupport.dateTime(transaction.getCreatedAt()));
        return vo;
    }
}
