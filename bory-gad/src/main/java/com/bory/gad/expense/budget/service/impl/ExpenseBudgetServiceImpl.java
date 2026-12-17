package com.bory.gad.expense.budget.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.base.domain.ExpenseBudgetPeriod;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseBudgetPeriodMapper;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.dto.ExpenseBudgetActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetStatusRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetUpsertRequest;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.service.IExpenseBudgetService;
import com.bory.gad.expense.budget.vo.ExpenseBudgetVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政费用预算编排（gad_expense_budget）：budget_no 由系统按 GAD_EXPENSE_BUDGET 生成（公司内唯一）；
 * 预算期间必填且同公司 OPEN；分类同公司校验、部门为正整数；budget_amount &gt; 0；
 * available_amount = budget_amount + adjusted_amount - consumed_amount（actual 为统计口径不重复扣减）；
 * 状态 DRAFT → ACTIVE/CLOSED、ACTIVE ↔ FROZEN、ACTIVE/FROZEN → CLOSED；仅 DRAFT 可编辑；
 * 金额变更不得使可用金额为负（BLOCK 控制模式严格校验）；不提供物理删除。
 */
@Service
public class ExpenseBudgetServiceImpl implements IExpenseBudgetService {

    private static final String BIZ = ExpenseBudgetConstants.BIZ_BUDGET;

    private final ExpenseBudgetTxService txService;

    private final ExpenseBudgetMapper budgetMapper;

    private final ExpenseBudgetPeriodMapper periodMapper;

    private final ExpenseCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseBudgetServiceImpl(ExpenseBudgetTxService txService,
                                    ExpenseBudgetMapper budgetMapper,
                                    ExpenseBudgetPeriodMapper periodMapper,
                                    ExpenseCategoryMapper categoryMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.budgetMapper = budgetMapper;
        this.periodMapper = periodMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseBudgetVO> page(ExpenseBudgetQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBudgetSupport.requireCompany(query.getCompanyId());
        ExpenseBudgetSupport.optionalId(query.getBudgetPeriodId(), "预算期间ID");
        ExpenseBudgetSupport.optionalId(query.getExpenseCategoryId(), "费用分类ID");
        ExpenseBudgetSupport.optionalId(query.getDepartmentId(), "预算部门ID");
        String budgetStatus = StringUtils.hasText(query.getBudgetStatus())
                ? ExpenseBudgetSupport.normalizeOptionalOrNull(query.getBudgetStatus(),
                        ExpenseBudgetConstants.BUDGET_STATUSES, "预算状态") : null;
        String controlMode = StringUtils.hasText(query.getControlMode())
                ? ExpenseBudgetSupport.normalizeOptionalOrNull(query.getControlMode(),
                        ExpenseBudgetConstants.CONTROL_MODES, "控制模式") : null;
        String currencyCode = ExpenseBudgetSupport.optionalCurrencyOrNull(query.getCurrencyCode(),
                "币种");
        long pageNum = ExpenseBudgetSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBudgetSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseBudget>lambdaQuery()
                .eq(ExpenseBudget::getCompanyId, companyId)
                .eq(query.getBudgetPeriodId() != null,
                        ExpenseBudget::getBudgetPeriodId, query.getBudgetPeriodId())
                .eq(query.getExpenseCategoryId() != null,
                        ExpenseBudget::getExpenseCategoryId, query.getExpenseCategoryId())
                .eq(query.getDepartmentId() != null,
                        ExpenseBudget::getDepartmentId, query.getDepartmentId())
                .eq(budgetStatus != null, ExpenseBudget::getBudgetStatus, budgetStatus)
                .eq(controlMode != null, ExpenseBudget::getControlMode, controlMode)
                .eq(currencyCode != null, ExpenseBudget::getCurrencyCode, currencyCode);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseBudget::getBudgetNo, keyword)
                    .or().like(ExpenseBudget::getBudgetName, keyword));
        }
        wrapper.orderByDesc(ExpenseBudget::getCreatedAt).orderByDesc(ExpenseBudget::getId);
        Page<ExpenseBudget> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseBudget> source = budgetMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseBudgetVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseBudget> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseBudgetVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBudgetSupport.requireCompany(companyId);
        Long budgetId = ValueFormats.requireId(id, "预算ID");
        return toVO(requireAccessible(resolvedCompanyId, budgetId));
    }

    @Override
    public String create(ExpenseBudgetUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBudgetSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseBudgetSupport.reasonOrDefault(request.getReason(),
                ExpenseBudgetConstants.DEFAULT_BUDGET_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        Fields fields = normalizeFields(request);
        validateReferences(companyId, fields);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_CREATE,
                ExpenseBudgetSupport.str(companyId),
                fields.budgetName,
                ExpenseBudgetSupport.str(fields.budgetPeriodId),
                ExpenseBudgetSupport.str(fields.expenseCategoryId),
                ExpenseBudgetSupport.str(fields.departmentId),
                ExpenseBudgetSupport.str(fields.costCenterCode),
                fields.currencyCode,
                ExpenseBudgetSupport.decimal(fields.budgetAmount),
                fields.controlMode,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseBudget budget = new ExpenseBudget();
        budget.setCompanyId(companyId);
        budget.setBudgetName(fields.budgetName);
        budget.setBudgetPeriodId(fields.budgetPeriodId);
        budget.setExpenseCategoryId(fields.expenseCategoryId);
        budget.setDepartmentId(fields.departmentId);
        budget.setCostCenterCode(fields.costCenterCode);
        budget.setCurrencyCode(fields.currencyCode);
        budget.setBudgetAmount(fields.budgetAmount);
        budget.setAdjustedAmount(ExpenseBudgetSupport.scaled(BigDecimal.ZERO));
        budget.setConsumedAmount(ExpenseBudgetSupport.scaled(BigDecimal.ZERO));
        budget.setActualAmount(ExpenseBudgetSupport.scaled(BigDecimal.ZERO));
        budget.setAvailableAmount(fields.budgetAmount);
        budget.setControlMode(fields.controlMode);
        return String.valueOf(txService.create(budget, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseBudgetUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBudgetSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long budgetId = ValueFormats.requireId(id, "预算ID");
        String reason = ExpenseBudgetSupport.reasonOrDefault(request.getReason(),
                ExpenseBudgetConstants.DEFAULT_BUDGET_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        Fields fields = normalizeFields(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_UPDATE,
                ExpenseBudgetSupport.str(companyId),
                ExpenseBudgetSupport.str(budgetId),
                fields.budgetName,
                ExpenseBudgetSupport.str(fields.budgetPeriodId),
                ExpenseBudgetSupport.str(fields.expenseCategoryId),
                ExpenseBudgetSupport.str(fields.departmentId),
                ExpenseBudgetSupport.str(fields.costCenterCode),
                fields.currencyCode,
                ExpenseBudgetSupport.decimal(fields.budgetAmount),
                fields.controlMode,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudget current = requireAccessible(companyId, budgetId);
        if (!ExpenseBudgetConstants.isBudgetEditable(current.getBudgetStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的预算允许修改，当前状态："
                    + current.getBudgetStatus());
        }
        validateReferences(companyId, fields);
        BigDecimal adjusted = ExpenseBudgetSupport.scaled(current.getAdjustedAmount());
        BigDecimal consumed = ExpenseBudgetSupport.scaled(current.getConsumedAmount());
        BigDecimal oldAvailable = ExpenseBudgetSupport.available(current.getBudgetAmount(),
                adjusted, consumed);
        BigDecimal newAvailable = ExpenseBudgetSupport.available(fields.budgetAmount, adjusted,
                consumed);
        if (newAvailable.compareTo(BigDecimal.ZERO) < 0) {
            if (ExpenseBudgetConstants.CONTROL_MODE_BLOCK.equals(fields.controlMode)) {
                throw new ServiceException("BLOCK 控制模式下预算可用金额不能为负数：预算金额 "
                        + ExpenseBudgetSupport.decimal(fields.budgetAmount) + "，已调整 "
                        + ExpenseBudgetSupport.decimal(adjusted) + "，已占用 "
                        + ExpenseBudgetSupport.decimal(consumed));
            }
            if (oldAvailable.compareTo(BigDecimal.ZERO) >= 0) {
                throw new ServiceException("预算金额调整后可用金额不能为负数：预算金额 "
                        + ExpenseBudgetSupport.decimal(fields.budgetAmount) + "，已调整 "
                        + ExpenseBudgetSupport.decimal(adjusted) + "，已占用 "
                        + ExpenseBudgetSupport.decimal(consumed));
            }
        }
        ExpenseBudget patch = new ExpenseBudget();
        patch.setBudgetName(fields.budgetName);
        patch.setBudgetPeriodId(fields.budgetPeriodId);
        patch.setExpenseCategoryId(fields.expenseCategoryId);
        patch.setDepartmentId(fields.departmentId);
        patch.setCostCenterCode(fields.costCenterCode);
        patch.setCurrencyCode(fields.currencyCode);
        patch.setBudgetAmount(fields.budgetAmount);
        patch.setAvailableAmount(newAvailable);
        patch.setControlMode(fields.controlMode);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ExpenseBudgetStatusRequest request,
                             String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBudgetSupport.resolveCompany(companyId,
                request == null ? null : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long budgetId = ValueFormats.requireId(id, "预算ID");
        String targetStatus = ExpenseBudgetSupport.normalizeRequired(
                request == null ? null : request.getStatus(),
                ExpenseBudgetConstants.BUDGET_STATUSES, "预算状态");
        String reason = ExpenseBudgetSupport.reasonOrDefault(request == null ? null
                        : request.getReason(),
                ExpenseBudgetConstants.DEFAULT_BUDGET_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_STATUS_CHANGE,
                ExpenseBudgetSupport.str(resolvedCompanyId),
                ExpenseBudgetSupport.str(budgetId),
                targetStatus,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudget current = requireAccessible(resolvedCompanyId, budgetId);
        if (!ExpenseBudgetConstants.canBudgetTransit(current.getBudgetStatus(), targetStatus)) {
            if (ExpenseBudgetConstants.BUDGET_STATUS_CLOSED.equals(current.getBudgetStatus())) {
                throw new ServiceException("已关闭(CLOSED)的预算不可再变更状态");
            }
            throw new ServiceException("预算状态不允许从 " + current.getBudgetStatus()
                    + " 流转到 " + targetStatus);
        }
        if (ExpenseBudgetConstants.BUDGET_STATUS_ACTIVE.equals(targetStatus)
                && ExpenseBudgetConstants.CONTROL_MODE_BLOCK.equals(
                        ExpenseBudgetSupport.upperOrNull(current.getControlMode()))) {
            BigDecimal available = ExpenseBudgetSupport.available(current.getBudgetAmount(),
                    current.getAdjustedAmount(), current.getConsumedAmount());
            if (available.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("BLOCK 控制模式下预算可用金额为负数（"
                        + ExpenseBudgetSupport.decimal(available) + "），不允许启用");
            }
        }
        txService.changeStatus(current, targetStatus, reason, operator, key, fingerprint);
    }

    @Override
    public ExpenseBudgetVO recalc(Long companyId, Long id, ExpenseBudgetActionRequest request,
                                  String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBudgetSupport.resolveCompany(companyId,
                request == null ? null : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long budgetId = ValueFormats.requireId(id, "预算ID");
        String reason = ExpenseBudgetSupport.reasonOrDefault(request == null ? null
                        : request.getReason(),
                ExpenseBudgetConstants.DEFAULT_BUDGET_RECALC_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_RECALC,
                ExpenseBudgetSupport.str(resolvedCompanyId),
                ExpenseBudgetSupport.str(budgetId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        ExpenseBudget current = requireAccessible(resolvedCompanyId, budgetId);
        if (replayed != null) {
            return toVO(current);
        }
        if (ExpenseBudgetConstants.BUDGET_STATUS_CLOSED.equals(current.getBudgetStatus())) {
            throw new ServiceException("已关闭(CLOSED)的预算不允许重算");
        }
        BigDecimal available = ExpenseBudgetSupport.available(current.getBudgetAmount(),
                current.getAdjustedAmount(), current.getConsumedAmount());
        if (available.compareTo(BigDecimal.ZERO) < 0
                && ExpenseBudgetConstants.CONTROL_MODE_BLOCK.equals(
                        ExpenseBudgetSupport.upperOrNull(current.getControlMode()))) {
            throw new ServiceException("BLOCK 控制模式下预算可用金额不能为负数：重算结果 "
                    + ExpenseBudgetSupport.decimal(available));
        }
        txService.recalc(current, available, reason, operator, key, fingerprint);
        ExpenseBudget result = copyOf(current);
        result.setAvailableAmount(available);
        result.setUpdatedBy(operator.getOperatorId());
        result.setUpdatedAt(LocalDateTime.now());
        return toVO(result);
    }

    private ExpenseBudget requireAccessible(Long companyId, Long budgetId) {
        ExpenseBudget budget = budgetMapper.selectById(budgetId);
        if (budget == null || !companyId.equals(budget.getCompanyId())) {
            throw new ServiceException("行政费用预算不存在");
        }
        return budget;
    }

    private Fields normalizeFields(ExpenseBudgetUpsertRequest request) {
        if (ExpenseBudgetSupport.trimToNull(request.getBudgetNo()) != null) {
            throw new ServiceException("预算编号由系统生成，不允许手工指定");
        }
        Fields fields = new Fields();
        fields.budgetName = ExpenseBudgetSupport.requireText(request.getBudgetName(), "预算名称",
                ExpenseBudgetConstants.BUDGET_NAME_MAX_LEN);
        fields.budgetPeriodId = ValueFormats.requireId(request.getBudgetPeriodId(), "预算期间ID");
        fields.expenseCategoryId = ExpenseBudgetSupport.optionalId(request.getExpenseCategoryId(),
                "费用分类ID");
        fields.departmentId = ExpenseBudgetSupport.optionalId(request.getDepartmentId(), "预算部门ID");
        fields.costCenterCode = ExpenseBudgetSupport.textOrNull(request.getCostCenterCode(),
                ExpenseBudgetConstants.COST_CENTER_MAX_LEN, "成本中心编码");
        fields.currencyCode = ExpenseBudgetSupport.requireCurrency(request.getCurrencyCode(), "币种");
        fields.budgetAmount = ExpenseBudgetSupport.requirePositiveAmount(request.getBudgetAmount(),
                "预算金额");
        fields.controlMode = ExpenseBudgetSupport.normalizeModeOrDefault(request.getControlMode());
        return fields;
    }

    private void validateReferences(Long companyId, Fields fields) {
        ExpenseBudgetPeriod period = periodMapper.selectById(fields.budgetPeriodId);
        if (period == null || !companyId.equals(period.getCompanyId())) {
            throw new ServiceException("预算期间不存在或不属于当前公司");
        }
        if (!ExpenseBudgetConstants.PERIOD_STATUS_OPEN.equals(
                ExpenseBudgetSupport.upperOrNull(period.getPeriodStatus()))) {
            throw new ServiceException("预算期间已关闭，不允许维护预算");
        }
        if (fields.expenseCategoryId != null) {
            ExpenseCategory category = categoryMapper.selectById(fields.expenseCategoryId);
            if (category == null || !companyId.equals(category.getCompanyId())) {
                throw new ServiceException("费用分类不存在或不属于当前公司");
            }
        }
    }

    private ExpenseBudgetVO toVO(ExpenseBudget budget) {
        ExpenseBudgetVO vo = new ExpenseBudgetVO();
        vo.setId(ValueFormats.id(budget.getId()));
        vo.setCompanyId(ValueFormats.id(budget.getCompanyId()));
        vo.setBudgetNo(budget.getBudgetNo());
        vo.setBudgetName(budget.getBudgetName());
        vo.setBudgetPeriodId(ValueFormats.id(budget.getBudgetPeriodId()));
        vo.setExpenseCategoryId(ValueFormats.id(budget.getExpenseCategoryId()));
        vo.setDepartmentId(ValueFormats.id(budget.getDepartmentId()));
        vo.setCostCenterCode(budget.getCostCenterCode());
        vo.setCurrencyCode(budget.getCurrencyCode());
        vo.setBudgetAmount(ExpenseBudgetSupport.decimal(budget.getBudgetAmount()));
        vo.setAdjustedAmount(ExpenseBudgetSupport.decimal(budget.getAdjustedAmount()));
        vo.setConsumedAmount(ExpenseBudgetSupport.decimal(budget.getConsumedAmount()));
        vo.setActualAmount(ExpenseBudgetSupport.decimal(budget.getActualAmount()));
        vo.setAvailableAmount(ExpenseBudgetSupport.decimal(budget.getAvailableAmount()));
        vo.setControlMode(budget.getControlMode());
        vo.setBudgetStatus(budget.getBudgetStatus());
        vo.setCreatedBy(ValueFormats.id(budget.getCreatedBy()));
        vo.setCreatedAt(ExpenseBudgetSupport.dateTime(budget.getCreatedAt()));
        vo.setUpdatedBy(ValueFormats.id(budget.getUpdatedBy()));
        vo.setUpdatedAt(ExpenseBudgetSupport.dateTime(budget.getUpdatedAt()));
        return vo;
    }

    private static ExpenseBudget copyOf(ExpenseBudget source) {
        ExpenseBudget copy = new ExpenseBudget();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBudgetNo(source.getBudgetNo());
        copy.setBudgetName(source.getBudgetName());
        copy.setBudgetPeriodId(source.getBudgetPeriodId());
        copy.setExpenseCategoryId(source.getExpenseCategoryId());
        copy.setDepartmentId(source.getDepartmentId());
        copy.setCostCenterCode(source.getCostCenterCode());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setBudgetAmount(source.getBudgetAmount());
        copy.setAdjustedAmount(source.getAdjustedAmount());
        copy.setConsumedAmount(source.getConsumedAmount());
        copy.setActualAmount(source.getActualAmount());
        copy.setAvailableAmount(source.getAvailableAmount());
        copy.setControlMode(source.getControlMode());
        copy.setBudgetStatus(source.getBudgetStatus());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedBy(source.getUpdatedBy());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private static final class Fields {
        private String budgetName;
        private Long budgetPeriodId;
        private Long expenseCategoryId;
        private Long departmentId;
        private String costCenterCode;
        private String currencyCode;
        private BigDecimal budgetAmount;
        private String controlMode;
    }
}
