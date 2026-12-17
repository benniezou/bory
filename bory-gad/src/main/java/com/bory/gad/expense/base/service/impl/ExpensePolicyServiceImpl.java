package com.bory.gad.expense.base.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.base.constants.ExpenseBaseConstants;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.domain.ExpensePolicy;
import com.bory.gad.expense.base.dto.ExpensePolicyQuery;
import com.bory.gad.expense.base.dto.ExpensePolicyStatusRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyUpsertRequest;
import com.bory.gad.expense.base.dto.ExpensePolicyVersionRequest;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import com.bory.gad.expense.base.mapper.ExpensePolicyMapper;
import com.bory.gad.expense.base.service.IExpensePolicyService;
import com.bory.gad.expense.base.vo.ExpensePolicyVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 行政费用政策编排（gad_expense_policy）：(company_id, policy_code, policy_version) 唯一；
 * policy_version 正整数；状态 DRAFT → ACTIVE ↔ INACTIVE，生效后可升级新版本（新版本初始 DRAFT）；
 * 仅 DRAFT 可编辑，policy_code/policy_version 不可变；分类可选但须存在同公司；币种 3 位；max_amount &gt; 0；
 * effective_from &lt;= effective_to；requires_invoice/requires_review/allow_over_budget 仅 0/1。
 */
@Service
public class ExpensePolicyServiceImpl implements IExpensePolicyService {

    private static final String BIZ = ExpenseBaseConstants.BIZ_POLICY;

    private final ExpensePolicyTxService txService;

    private final ExpensePolicyMapper policyMapper;

    private final ExpenseCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpensePolicyServiceImpl(ExpensePolicyTxService txService,
                                    ExpensePolicyMapper policyMapper,
                                    ExpenseCategoryMapper categoryMapper,
                                    IdempotencyGuard idempotencyGuard,
                                    CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.policyMapper = policyMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpensePolicyVO> page(ExpensePolicyQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseBaseSupport.requireCompany(query.getCompanyId());
        ExpenseBaseSupport.checkOptionalId(query.getCategoryId(), "费用分类ID");
        if (query.getPolicyVersion() != null && query.getPolicyVersion() <= 0) {
            throw new ServiceException("政策版本必须为正整数");
        }
        long pageNum = ExpenseBaseSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseBaseSupport.pageSize(query.getPageSize());
        String sourceDomain = query.getSourceDomain() == null ? null
                : ExpenseBaseSupport.upperOrNull(query.getSourceDomain());
        String status = StringUtils.hasText(query.getStatus())
                ? ExpenseBaseSupport.normalizeOptionalOrNull(query.getStatus(),
                        ExpenseBaseConstants.POLICY_STATUSES, "政策状态") : null;
        var wrapper = Wrappers.<ExpensePolicy>lambdaQuery()
                .eq(ExpensePolicy::getCompanyId, companyId)
                .eq(query.getCategoryId() != null, ExpensePolicy::getCategoryId, query.getCategoryId())
                .eq(sourceDomain != null, ExpensePolicy::getSourceDomain, sourceDomain)
                .eq(status != null, ExpensePolicy::getPolicyStatus, status)
                .eq(query.getPolicyVersion() != null, ExpensePolicy::getPolicyVersion,
                        query.getPolicyVersion());
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpensePolicy::getPolicyCode, keyword)
                    .or().like(ExpensePolicy::getPolicyName, keyword));
        }
        wrapper.orderByDesc(ExpensePolicy::getCreatedAt).orderByDesc(ExpensePolicy::getId);
        Page<ExpensePolicy> page = new Page<>(pageNum, pageSize);
        IPage<ExpensePolicy> source = policyMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpensePolicyVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpensePolicy> records = source.getRecords() == null ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpensePolicyVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseBaseSupport.requireCompany(companyId);
        Long policyId = ValueFormats.requireId(id, "费用政策ID");
        return toVO(requireAccessible(resolvedCompanyId, policyId));
    }

    @Override
    public String create(ExpensePolicyUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBaseSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Fields fields = normalizeFields(request);
        String reason = ExpenseBaseSupport.reasonOrDefault(request.getReason(),
                ExpenseBaseConstants.DEFAULT_POLICY_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBaseConstants.ACTION_CREATE, companyId, null, fields,
                reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        validateCategory(companyId, fields.categoryId);
        assertPolicyUnique(companyId, fields.policyCode, fields.policyVersion, null);
        ExpensePolicy policy = new ExpensePolicy();
        policy.setCompanyId(companyId);
        policy.setPolicyCode(fields.policyCode);
        applyFields(policy, fields);
        policy.setPolicyVersion(fields.policyVersion);
        policy.setPolicyStatus(fields.status == null
                ? ExpenseBaseConstants.POLICY_STATUS_DRAFT : fields.status);
        return String.valueOf(txService.create(policy, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpensePolicyUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseBaseSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long policyId = ValueFormats.requireId(id, "费用政策ID");
        Fields fields = normalizeFields(request);
        String reason = ExpenseBaseSupport.reasonOrDefault(request.getReason(),
                ExpenseBaseConstants.DEFAULT_POLICY_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = fingerprint(ExpenseBaseConstants.ACTION_UPDATE, companyId, policyId,
                fields, reason);
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpensePolicy current = requireAccessible(companyId, policyId);
        if (!ExpenseBaseConstants.isPolicyEditable(current.getPolicyStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的费用政策可修改，当前状态："
                    + current.getPolicyStatus());
        }
        if (!fields.policyCode.equals(current.getPolicyCode())) {
            throw new ServiceException("费用政策编码不允许修改");
        }
        int currentVersion = current.getPolicyVersion() == null
                ? ExpenseBaseConstants.DEFAULT_POLICY_VERSION : current.getPolicyVersion();
        if (fields.policyVersion != currentVersion) {
            throw new ServiceException("费用政策版本不允许修改，请通过升级版本接口处理");
        }
        if (fields.status != null && !fields.status.equals(current.getPolicyStatus())) {
            throw new ServiceException("费用政策状态请通过状态变更接口维护");
        }
        validateCategory(companyId, fields.categoryId);
        assertPolicyUnique(companyId, fields.policyCode, currentVersion, current.getId());
        ExpensePolicy patch = copy(current);
        applyFields(patch, fields);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ExpensePolicyStatusRequest request,
                             String rawKey) {
        ExpensePolicyStatusRequest req = request == null ? new ExpensePolicyStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBaseSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long policyId = ValueFormats.requireId(id, "费用政策ID");
        String targetStatus = ExpenseBaseSupport.normalizeRequired(req.getStatus(),
                ExpenseBaseConstants.POLICY_STATUSES, "费用政策状态");
        String reason = ExpenseBaseSupport.reasonOrDefault(req.getReason(),
                ExpenseBaseConstants.DEFAULT_POLICY_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ,
                ExpenseBaseConstants.ACTION_STATUS_CHANGE,
                ExpenseBaseSupport.str(resolvedCompanyId), ExpenseBaseSupport.str(policyId),
                targetStatus, reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpensePolicy current = requireAccessible(resolvedCompanyId, policyId);
        if (targetStatus.equals(current.getPolicyStatus())) {
            throw new ServiceException("费用政策当前已处于 " + targetStatus + " 状态，无需重复操作");
        }
        if (!ExpenseBaseConstants.canPolicyTransit(current.getPolicyStatus(), targetStatus)) {
            throw new ServiceException("费用政策状态不允许从 " + current.getPolicyStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.changeStatus(current, targetStatus, reason, operator, key, fingerprint);
    }

    @Override
    public String newVersion(Long companyId, Long id, ExpensePolicyVersionRequest request,
                             String rawKey) {
        ExpensePolicyVersionRequest req = request == null ? new ExpensePolicyVersionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseBaseSupport.resolveCompany(companyId, req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long policyId = ValueFormats.requireId(id, "费用政策ID");
        String reason = ExpenseBaseSupport.reasonOrDefault(req.getReason(),
                ExpenseBaseConstants.DEFAULT_POLICY_VERSION_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(List.of(BIZ,
                ExpenseBaseConstants.ACTION_NEW_VERSION,
                ExpenseBaseSupport.str(resolvedCompanyId), ExpenseBaseSupport.str(policyId), reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpensePolicy current = requireAccessible(resolvedCompanyId, policyId);
        if (!ExpenseBaseConstants.canNewPolicyVersion(current.getPolicyStatus())) {
            throw new ServiceException("仅已生效(ACTIVE)或已停用(INACTIVE)的费用政策允许升级版本，当前状态："
                    + current.getPolicyStatus());
        }
        int currentVersion = current.getPolicyVersion() == null
                ? ExpenseBaseConstants.DEFAULT_POLICY_VERSION : current.getPolicyVersion();
        int newVersion = currentVersion + 1;
        assertPolicyUnique(resolvedCompanyId, current.getPolicyCode(), newVersion, null);
        ExpensePolicy created = copy(current);
        created.setPolicyVersion(newVersion);
        created.setPolicyStatus(ExpenseBaseConstants.POLICY_STATUS_DRAFT);
        return String.valueOf(txService.newVersion(current, created, reason, operator, key,
                fingerprint));
    }

    // ------------------------------------------------------------ 内部

    private ExpensePolicy requireAccessible(Long companyId, Long policyId) {
        ExpensePolicy policy = policyMapper.selectById(policyId);
        if (policy == null || !companyId.equals(policy.getCompanyId())) {
            throw new ServiceException("费用政策不存在或无权访问");
        }
        return policy;
    }

    private void validateCategory(Long companyId, Long categoryId) {
        if (categoryId == null) {
            return;
        }
        ExpenseCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !companyId.equals(category.getCompanyId())) {
            throw new ServiceException("适用费用分类不存在或无权访问");
        }
    }

    private void assertPolicyUnique(Long companyId, String policyCode, int policyVersion,
                                    Long excludeId) {
        var wrapper = Wrappers.<ExpensePolicy>lambdaQuery()
                .eq(ExpensePolicy::getCompanyId, companyId)
                .eq(ExpensePolicy::getPolicyCode, policyCode)
                .eq(ExpensePolicy::getPolicyVersion, policyVersion);
        if (excludeId != null) {
            wrapper.ne(ExpensePolicy::getId, excludeId);
        }
        Long count = policyMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("费用政策编码及版本已存在");
        }
    }

    private static Fields normalizeFields(ExpensePolicyUpsertRequest request) {
        Fields fields = new Fields();
        fields.policyCode = ExpenseBaseSupport.requireText(request.getPolicyCode(), "费用政策编码",
                ExpenseBaseConstants.POLICY_CODE_MAX_LEN);
        fields.policyName = ExpenseBaseSupport.requireText(request.getPolicyName(), "费用政策名称",
                ExpenseBaseConstants.POLICY_NAME_MAX_LEN);
        fields.categoryId = ExpenseBaseSupport.optionalId(request.getCategoryId(), "费用分类ID");
        String sourceDomain = ExpenseBaseSupport.textOrNull(request.getSourceDomain(),
                ExpenseBaseConstants.SOURCE_DOMAIN_MAX_LEN, "适用业务域");
        fields.sourceDomain = sourceDomain == null ? null : sourceDomain.toUpperCase();
        fields.maxAmount = ExpenseBaseSupport.optionalPositiveAmount(request.getMaxAmount(),
                "单笔金额上限");
        fields.currencyCode = ExpenseBaseSupport.optionalCurrency(request.getCurrencyCode(),
                "适用币种");
        fields.requiresInvoice = ExpenseBaseSupport.flag(request.getRequiresInvoice(), "是否要求发票");
        fields.requiresReview = ExpenseBaseSupport.flag(request.getRequiresReview(), "是否需要人工审核");
        fields.allowOverBudget = ExpenseBaseSupport.flag(request.getAllowOverBudget(), "是否允许超预算");
        if (request.getEffectiveFrom() == null) {
            throw new ServiceException("生效日期不能为空");
        }
        fields.effectiveFrom = request.getEffectiveFrom();
        fields.effectiveTo = request.getEffectiveTo();
        ExpenseBaseSupport.assertDateRange(fields.effectiveFrom, fields.effectiveTo,
                "失效日期不能早于生效日期");
        int version = request.getPolicyVersion() == null
                ? ExpenseBaseConstants.DEFAULT_POLICY_VERSION : request.getPolicyVersion();
        if (version <= 0) {
            throw new ServiceException("政策版本必须为正整数");
        }
        fields.policyVersion = version;
        fields.status = ExpenseBaseSupport.normalizeOptionalOrNull(request.getStatus(),
                ExpenseBaseConstants.POLICY_STATUSES, "费用政策状态");
        fields.policyDescription = ExpenseBaseSupport.textOrNull(request.getPolicyDescription(),
                ExpenseBaseConstants.POLICY_DESCRIPTION_MAX_LEN, "政策说明");
        return fields;
    }

    private static void applyFields(ExpensePolicy policy, Fields fields) {
        policy.setPolicyName(fields.policyName);
        policy.setCategoryId(fields.categoryId);
        policy.setSourceDomain(fields.sourceDomain);
        policy.setMaxAmount(fields.maxAmount);
        policy.setCurrencyCode(fields.currencyCode);
        policy.setRequiresInvoice(fields.requiresInvoice);
        policy.setRequiresReview(fields.requiresReview);
        policy.setAllowOverBudget(fields.allowOverBudget);
        policy.setEffectiveFrom(fields.effectiveFrom);
        policy.setEffectiveTo(fields.effectiveTo);
        policy.setPolicyDescription(fields.policyDescription);
    }

    private static String fingerprint(String action, Long companyId, Long policyId, Fields fields,
                                      String reason) {
        List<String> parts = new ArrayList<>();
        parts.add(BIZ);
        parts.add(action);
        parts.add(ExpenseBaseSupport.str(companyId));
        parts.add(ExpenseBaseSupport.str(policyId));
        parts.add(fields.policyCode);
        parts.add(fields.policyName);
        parts.add(ExpenseBaseSupport.str(fields.categoryId));
        parts.add(fields.sourceDomain);
        parts.add(ExpenseBaseSupport.decimal(fields.maxAmount));
        parts.add(fields.currencyCode);
        parts.add(ExpenseBaseSupport.str(fields.requiresInvoice));
        parts.add(ExpenseBaseSupport.str(fields.requiresReview));
        parts.add(ExpenseBaseSupport.str(fields.allowOverBudget));
        parts.add(ExpenseBaseSupport.date(fields.effectiveFrom));
        parts.add(ExpenseBaseSupport.date(fields.effectiveTo));
        parts.add(ExpenseBaseSupport.str(fields.policyVersion));
        parts.add(fields.status);
        parts.add(fields.policyDescription);
        parts.add(reason);
        return RequestFingerprint.of(parts);
    }

    private static ExpensePolicy copy(ExpensePolicy source) {
        ExpensePolicy copy = new ExpensePolicy();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setPolicyCode(source.getPolicyCode());
        copy.setPolicyName(source.getPolicyName());
        copy.setCategoryId(source.getCategoryId());
        copy.setSourceDomain(source.getSourceDomain());
        copy.setMaxAmount(source.getMaxAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setRequiresInvoice(source.getRequiresInvoice());
        copy.setRequiresReview(source.getRequiresReview());
        copy.setAllowOverBudget(source.getAllowOverBudget());
        copy.setEffectiveFrom(source.getEffectiveFrom());
        copy.setEffectiveTo(source.getEffectiveTo());
        copy.setPolicyVersion(source.getPolicyVersion());
        copy.setPolicyStatus(source.getPolicyStatus());
        copy.setPolicyDescription(source.getPolicyDescription());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    private ExpensePolicyVO toVO(ExpensePolicy policy) {
        ExpensePolicyVO vo = new ExpensePolicyVO();
        vo.setId(ValueFormats.id(policy.getId()));
        vo.setCompanyId(ValueFormats.id(policy.getCompanyId()));
        vo.setPolicyCode(policy.getPolicyCode());
        vo.setPolicyName(policy.getPolicyName());
        vo.setCategoryId(ValueFormats.id(policy.getCategoryId()));
        vo.setSourceDomain(policy.getSourceDomain());
        vo.setMaxAmount(ExpenseBaseSupport.decimal(policy.getMaxAmount()));
        vo.setCurrencyCode(policy.getCurrencyCode());
        vo.setRequiresInvoice(policy.getRequiresInvoice());
        vo.setRequiresReview(policy.getRequiresReview());
        vo.setAllowOverBudget(policy.getAllowOverBudget());
        vo.setEffectiveFrom(ExpenseBaseSupport.date(policy.getEffectiveFrom()));
        vo.setEffectiveTo(ExpenseBaseSupport.date(policy.getEffectiveTo()));
        vo.setPolicyVersion(policy.getPolicyVersion());
        vo.setPolicyStatus(policy.getPolicyStatus());
        vo.setPolicyDescription(policy.getPolicyDescription());
        vo.setCreatedBy(ValueFormats.id(policy.getCreatedBy()));
        vo.setCreatedAt(ExpenseBaseSupport.dateTime(policy.getCreatedAt()));
        vo.setUpdatedAt(ExpenseBaseSupport.dateTime(policy.getUpdatedAt()));
        return vo;
    }

    private static final class Fields {
        private String policyCode;
        private String policyName;
        private Long categoryId;
        private String sourceDomain;
        private BigDecimal maxAmount;
        private String currencyCode;
        private Integer requiresInvoice;
        private Integer requiresReview;
        private Integer allowOverBudget;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private int policyVersion;
        private String status;
        private String policyDescription;
    }
}
