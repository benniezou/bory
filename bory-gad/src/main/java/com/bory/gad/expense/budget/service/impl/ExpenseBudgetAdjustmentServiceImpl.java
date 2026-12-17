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
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.domain.ExpenseBudgetAdjustment;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentActionRequest;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentQuery;
import com.bory.gad.expense.budget.dto.ExpenseBudgetAdjustmentUpsertRequest;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetAdjustmentMapper;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import com.bory.gad.expense.budget.service.IExpenseBudgetAdjustmentService;
import com.bory.gad.expense.budget.vo.ExpenseBudgetAdjustmentVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 预算调整单编排（gad_expense_budget_adjustment）：adjustment_no 由系统按 GAD_EXPENSE_BUDGET_ADJUSTMENT 生成；
 * 类型 INCREASE/DECREASE/TRANSFER；金额 &gt; 0；币种与预算一致（TRANSFER 调出/调入预算同币种且不能相同）；
 * 调整原因必填；状态 DRAFT → CONFIRMED、DRAFT/CONFIRMED → CANCELLED，仅 DRAFT 可编辑，CANCELLED 终态；
 * 确认须复核人且不得与创建人相同，确认时同事务原子更新预算 adjusted/available 并校验调减/调出后可用金额不为负。
 */
@Service
public class ExpenseBudgetAdjustmentServiceImpl implements IExpenseBudgetAdjustmentService {

    private static final String BIZ = ExpenseBudgetConstants.BIZ_BUDGET_ADJUSTMENT;

    private final ExpenseBudgetAdjustmentTxService txService;

    private final ExpenseBudgetAdjustmentMapper adjustmentMapper;

    private final ExpenseBudgetMapper budgetMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseBudgetAdjustmentServiceImpl(ExpenseBudgetAdjustmentTxService txService,
                                              ExpenseBudgetAdjustmentMapper adjustmentMapper,
                                              ExpenseBudgetMapper budgetMapper,
                                              IdempotencyGuard idempotencyGuard,
                                              CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.adjustmentMapper = adjustmentMapper;
        this.budgetMapper = budgetMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseBudgetAdjustmentVO> page(ExpenseBudgetAdjustmentQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBudgetSupport.requireCompany(query.getCompanyId());
        ExpenseBudgetSupport.optionalId(query.getBudgetId(), "预算ID");
        ExpenseBudgetSupport.optionalId(query.getSourceBudgetId(), "调出预算ID");
        ExpenseBudgetSupport.optionalId(query.getTargetBudgetId(), "调入预算ID");
        String adjustmentType = StringUtils.hasText(query.getAdjustmentType())
                ? ExpenseBudgetSupport.normalizeOptionalOrNull(query.getAdjustmentType(),
                        ExpenseBudgetConstants.ADJUSTMENT_TYPES, "调整类型") : null;
        String adjustmentStatus = StringUtils.hasText(query.getAdjustmentStatus())
                ? ExpenseBudgetSupport.normalizeOptionalOrNull(query.getAdjustmentStatus(),
                        ExpenseBudgetConstants.ADJUSTMENT_STATUSES, "调整状态") : null;
        long pageNum = ExpenseBudgetSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBudgetSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseBudgetAdjustment>lambdaQuery()
                .eq(ExpenseBudgetAdjustment::getCompanyId, companyId)
                .eq(query.getBudgetId() != null,
                        ExpenseBudgetAdjustment::getBudgetId, query.getBudgetId())
                .eq(query.getSourceBudgetId() != null,
                        ExpenseBudgetAdjustment::getSourceBudgetId, query.getSourceBudgetId())
                .eq(query.getTargetBudgetId() != null,
                        ExpenseBudgetAdjustment::getTargetBudgetId, query.getTargetBudgetId())
                .eq(adjustmentType != null,
                        ExpenseBudgetAdjustment::getAdjustmentType, adjustmentType)
                .eq(adjustmentStatus != null,
                        ExpenseBudgetAdjustment::getAdjustmentStatus, adjustmentStatus);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseBudgetAdjustment::getAdjustmentNo, keyword)
                    .or().like(ExpenseBudgetAdjustment::getAdjustmentReason, keyword));
        }
        wrapper.orderByDesc(ExpenseBudgetAdjustment::getCreatedAt)
                .orderByDesc(ExpenseBudgetAdjustment::getId);
        Page<ExpenseBudgetAdjustment> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseBudgetAdjustment> source = adjustmentMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseBudgetAdjustmentVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseBudgetAdjustment> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseBudgetAdjustmentVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBudgetSupport.requireCompany(companyId);
        Long adjustmentId = ValueFormats.requireId(id, "预算调整单ID");
        return toVO(requireAccessible(resolvedCompanyId, adjustmentId));
    }

    @Override
    public String create(ExpenseBudgetAdjustmentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBudgetSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseBudgetSupport.reasonOrDefault(request.getReason(),
                ExpenseBudgetConstants.DEFAULT_ADJUSTMENT_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        Fields fields = normalizeFields(request);
        validateBudgets(companyId, fields);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_CREATE,
                ExpenseBudgetSupport.str(companyId),
                fields.type,
                ExpenseBudgetSupport.str(fields.budgetId),
                ExpenseBudgetSupport.decimal(fields.amount),
                fields.currencyCode,
                ExpenseBudgetSupport.str(fields.sourceBudgetId),
                ExpenseBudgetSupport.str(fields.targetBudgetId),
                fields.adjustmentReason,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseBudgetAdjustment adjustment = new ExpenseBudgetAdjustment();
        adjustment.setCompanyId(companyId);
        adjustment.setBudgetId(fields.budgetId);
        adjustment.setAdjustmentType(fields.type);
        adjustment.setAdjustmentAmount(fields.amount);
        adjustment.setCurrencyCode(fields.currencyCode);
        adjustment.setSourceBudgetId(fields.sourceBudgetId);
        adjustment.setTargetBudgetId(fields.targetBudgetId);
        adjustment.setAdjustmentReason(fields.adjustmentReason);
        return String.valueOf(txService.create(adjustment, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseBudgetAdjustmentUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBudgetSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long adjustmentId = ValueFormats.requireId(id, "预算调整单ID");
        String reason = ExpenseBudgetSupport.reasonOrDefault(request.getReason(),
                ExpenseBudgetConstants.DEFAULT_ADJUSTMENT_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        Fields fields = normalizeFields(request);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_UPDATE,
                ExpenseBudgetSupport.str(companyId),
                ExpenseBudgetSupport.str(adjustmentId),
                fields.type,
                ExpenseBudgetSupport.str(fields.budgetId),
                ExpenseBudgetSupport.decimal(fields.amount),
                fields.currencyCode,
                ExpenseBudgetSupport.str(fields.sourceBudgetId),
                ExpenseBudgetSupport.str(fields.targetBudgetId),
                fields.adjustmentReason,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudgetAdjustment current = requireAccessible(companyId, adjustmentId);
        if (!ExpenseBudgetConstants.isAdjustmentEditable(current.getAdjustmentStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的预算调整单允许修改，当前状态："
                    + current.getAdjustmentStatus());
        }
        validateBudgets(companyId, fields);
        ExpenseBudgetAdjustment patch = new ExpenseBudgetAdjustment();
        patch.setBudgetId(fields.budgetId);
        patch.setAdjustmentType(fields.type);
        patch.setAdjustmentAmount(fields.amount);
        patch.setCurrencyCode(fields.currencyCode);
        patch.setSourceBudgetId(fields.sourceBudgetId);
        patch.setTargetBudgetId(fields.targetBudgetId);
        patch.setAdjustmentReason(fields.adjustmentReason);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void confirm(Long companyId, Long id, ExpenseBudgetAdjustmentActionRequest request,
                        String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBudgetSupport.resolveCompany(companyId,
                request == null ? null : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long adjustmentId = ValueFormats.requireId(id, "预算调整单ID");
        String reason = ExpenseBudgetSupport.reasonOrDefault(request == null ? null
                        : request.getReason(),
                ExpenseBudgetConstants.DEFAULT_ADJUSTMENT_CONFIRM_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_CONFIRM,
                ExpenseBudgetSupport.str(resolvedCompanyId),
                ExpenseBudgetSupport.str(adjustmentId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudgetAdjustment current = requireAccessible(resolvedCompanyId, adjustmentId);
        if (!ExpenseBudgetConstants.canAdjustmentTransit(current.getAdjustmentStatus(),
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_CONFIRMED)) {
            if (ExpenseBudgetConstants.ADJUSTMENT_STATUS_CANCELLED.equals(
                    current.getAdjustmentStatus())) {
                throw new ServiceException("已取消(CANCELLED)的预算调整单不可确认");
            }
            if (ExpenseBudgetConstants.ADJUSTMENT_STATUS_CONFIRMED.equals(
                    current.getAdjustmentStatus())) {
                throw new ServiceException("预算调整单已确认，不可重复确认");
            }
            throw new ServiceException("预算调整单状态不允许确认：" + current.getAdjustmentStatus());
        }
        if (Objects.equals(operator.getOperatorId(), current.getCreatedBy())) {
            throw new ServiceException("复核人不能与创建人相同");
        }
        txService.confirm(current, operator, reason, key, fingerprint);
    }

    @Override
    public void cancel(Long companyId, Long id, ExpenseBudgetAdjustmentActionRequest request,
                       String rawKey) {
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBudgetSupport.resolveCompany(companyId,
                request == null ? null : request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long adjustmentId = ValueFormats.requireId(id, "预算调整单ID");
        String reason = ExpenseBudgetSupport.reasonOrDefault(request == null ? null
                        : request.getReason(),
                ExpenseBudgetConstants.DEFAULT_ADJUSTMENT_CANCEL_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseBudgetConstants.ACTION_CANCEL,
                ExpenseBudgetSupport.str(resolvedCompanyId),
                ExpenseBudgetSupport.str(adjustmentId),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseBudgetAdjustment current = requireAccessible(resolvedCompanyId, adjustmentId);
        if (!ExpenseBudgetConstants.canAdjustmentTransit(current.getAdjustmentStatus(),
                ExpenseBudgetConstants.ADJUSTMENT_STATUS_CANCELLED)) {
            if (ExpenseBudgetConstants.ADJUSTMENT_STATUS_CANCELLED.equals(
                    current.getAdjustmentStatus())) {
                throw new ServiceException("预算调整单已取消(CANCELLED)，不可重复取消");
            }
            throw new ServiceException("预算调整单状态不允许取消：" + current.getAdjustmentStatus());
        }
        txService.cancel(current, reason, operator, key, fingerprint);
    }

    private ExpenseBudgetAdjustment requireAccessible(Long companyId, Long adjustmentId) {
        ExpenseBudgetAdjustment adjustment = adjustmentMapper.selectById(adjustmentId);
        if (adjustment == null || !companyId.equals(adjustment.getCompanyId())) {
            throw new ServiceException("预算调整单不存在");
        }
        return adjustment;
    }

    private Fields normalizeFields(ExpenseBudgetAdjustmentUpsertRequest request) {
        if (ExpenseBudgetSupport.trimToNull(request.getAdjustmentNo()) != null) {
            throw new ServiceException("预算调整单号由系统生成，不允许手工指定");
        }
        Fields fields = new Fields();
        fields.type = ExpenseBudgetSupport.normalizeRequired(request.getAdjustmentType(),
                ExpenseBudgetConstants.ADJUSTMENT_TYPES, "调整类型");
        fields.amount = ExpenseBudgetSupport.requirePositiveAmount(
                request.getAdjustmentAmount(), "调整金额");
        fields.currencyCode = ExpenseBudgetSupport.requireCurrency(request.getCurrencyCode(), "币种");
        fields.budgetId = ValueFormats.requireId(request.getBudgetId(), "预算ID");
        fields.adjustmentReason = ExpenseBudgetSupport.requireText(request.getAdjustmentReason(),
                "调整原因", ExpenseBudgetConstants.REASON_MAX_LEN);
        if (ExpenseBudgetConstants.ADJUSTMENT_TYPE_TRANSFER.equals(fields.type)) {
            fields.sourceBudgetId = ValueFormats.requireId(request.getSourceBudgetId(), "调出预算ID");
            fields.targetBudgetId = ValueFormats.requireId(request.getTargetBudgetId(), "调入预算ID");
            if (fields.sourceBudgetId.equals(fields.targetBudgetId)) {
                throw new ServiceException("调出预算与调入预算不能相同");
            }
        } else {
            // INCREASE/DECREASE 仅使用 budget_id，source/target 归一为 null
            fields.sourceBudgetId = null;
            fields.targetBudgetId = null;
        }
        return fields;
    }

    private void validateBudgets(Long companyId, Fields fields) {
        ExpenseBudget budget = requireAdjustableBudget(companyId, fields.budgetId, "行政费用预算");
        assertCurrencyMatch(fields, budget, "预算");
        if (ExpenseBudgetConstants.ADJUSTMENT_TYPE_TRANSFER.equals(fields.type)) {
            ExpenseBudget source = requireAdjustableBudget(companyId, fields.sourceBudgetId,
                    "调出预算");
            ExpenseBudget target = requireAdjustableBudget(companyId, fields.targetBudgetId,
                    "调入预算");
            assertCurrencyMatch(fields, source, "调出预算");
            assertCurrencyMatch(fields, target, "调入预算");
        }
    }

    private ExpenseBudget requireAdjustableBudget(Long companyId, Long budgetId, String label) {
        ExpenseBudget budget = budgetMapper.selectById(budgetId);
        if (budget == null || !companyId.equals(budget.getCompanyId())) {
            throw new ServiceException(label + "不存在或不属于当前公司");
        }
        if (!ExpenseBudgetConstants.isAdjustmentAllowedStatus(budget.getBudgetStatus())) {
            throw new ServiceException(label + "已关闭(CLOSED)，不允许调整");
        }
        return budget;
    }

    private static void assertCurrencyMatch(Fields fields, ExpenseBudget budget, String label) {
        if (!Objects.equals(fields.currencyCode,
                ExpenseBudgetSupport.upperOrNull(budget.getCurrencyCode()))) {
            throw new ServiceException("调整币种与" + label + "币种不一致");
        }
    }

    private ExpenseBudgetAdjustmentVO toVO(ExpenseBudgetAdjustment adjustment) {
        ExpenseBudgetAdjustmentVO vo = new ExpenseBudgetAdjustmentVO();
        vo.setId(ValueFormats.id(adjustment.getId()));
        vo.setCompanyId(ValueFormats.id(adjustment.getCompanyId()));
        vo.setAdjustmentNo(adjustment.getAdjustmentNo());
        vo.setBudgetId(ValueFormats.id(adjustment.getBudgetId()));
        vo.setAdjustmentType(adjustment.getAdjustmentType());
        vo.setAdjustmentAmount(ExpenseBudgetSupport.decimal(adjustment.getAdjustmentAmount()));
        vo.setCurrencyCode(adjustment.getCurrencyCode());
        vo.setSourceBudgetId(ValueFormats.id(adjustment.getSourceBudgetId()));
        vo.setTargetBudgetId(ValueFormats.id(adjustment.getTargetBudgetId()));
        vo.setAdjustmentReason(adjustment.getAdjustmentReason());
        vo.setAdjustmentStatus(adjustment.getAdjustmentStatus());
        vo.setReviewedBy(ValueFormats.id(adjustment.getReviewedBy()));
        vo.setReviewedAt(ExpenseBudgetSupport.dateTime(adjustment.getReviewedAt()));
        vo.setCreatedBy(ValueFormats.id(adjustment.getCreatedBy()));
        vo.setCreatedAt(ExpenseBudgetSupport.dateTime(adjustment.getCreatedAt()));
        return vo;
    }

    private static final class Fields {
        private String type;
        private BigDecimal amount;
        private String currencyCode;
        private Long budgetId;
        private Long sourceBudgetId;
        private Long targetBudgetId;
        private String adjustmentReason;
    }
}
