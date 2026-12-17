package com.bory.gad.expense.allocation.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.CompanyScopeResolver;
import com.bory.gad.common.support.IdempotencyGuard;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.common.support.RequestFingerprint;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import com.bory.gad.expense.allocation.domain.ExpenseAllocationRule;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationPreviewItem;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRulePreviewRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleQuery;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleStatusRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleUpsertRequest;
import com.bory.gad.expense.allocation.dto.ExpenseAllocationRuleVersionRequest;
import com.bory.gad.expense.allocation.mapper.ExpenseAllocationRuleMapper;
import com.bory.gad.expense.allocation.service.IExpenseAllocationRuleService;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationPreviewLineVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationRulePreviewVO;
import com.bory.gad.expense.allocation.vo.ExpenseAllocationRuleVO;
import com.bory.gad.expense.base.domain.ExpenseCategory;
import com.bory.gad.expense.base.mapper.ExpenseCategoryMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 费用分摊规则编排（gad_expense_allocation_rule）：(company_id, rule_code, rule_version) 唯一；
 * 状态 DRAFT → ACTIVE/INACTIVE、ACTIVE ↔ INACTIVE；仅 DRAFT 可编辑，可升级新版本（旧版本保留）；
 * rule_config 如填须为合法 JSON；按规则试算支持比例合计=1校验与金额尾差归最后一行处理。
 */
@Service
public class ExpenseAllocationRuleServiceImpl implements IExpenseAllocationRuleService {

    private static final String BIZ = ExpenseAllocationConstants.BIZ_ALLOCATION_RULE;

    private final ExpenseAllocationRuleTxService txService;

    private final ExpenseAllocationRuleMapper ruleMapper;

    private final ExpenseCategoryMapper categoryMapper;

    private final IdempotencyGuard idempotencyGuard;

    private final CompanyScopeResolver companyScopeResolver;

    public ExpenseAllocationRuleServiceImpl(ExpenseAllocationRuleTxService txService,
                                            ExpenseAllocationRuleMapper ruleMapper,
                                            ExpenseCategoryMapper categoryMapper,
                                            IdempotencyGuard idempotencyGuard,
                                            CompanyScopeResolver companyScopeResolver) {
        this.txService = txService;
        this.ruleMapper = ruleMapper;
        this.categoryMapper = categoryMapper;
        this.idempotencyGuard = idempotencyGuard;
        this.companyScopeResolver = companyScopeResolver;
    }

    @Override
    public IPage<ExpenseAllocationRuleVO> page(ExpenseAllocationRuleQuery query) {
        if (query == null) {
            throw new ServiceException("查询条件不能为空");
        }
        Long companyId = ExpenseAllocationSupport.requireCompany(query.getCompanyId());
        ExpenseAllocationSupport.checkOptionalId(query.getExpenseCategoryId(), "费用分类ID");
        String ruleType = StringUtils.hasText(query.getRuleType())
                ? ExpenseAllocationSupport.normalizeOptionalOrNull(query.getRuleType(),
                        ExpenseAllocationConstants.RULE_TYPES, "规则类型") : null;
        String ruleStatus = StringUtils.hasText(query.getRuleStatus())
                ? ExpenseAllocationSupport.normalizeOptionalOrNull(query.getRuleStatus(),
                        ExpenseAllocationConstants.RULE_STATUSES, "规则状态") : null;
        String sourceDomain = StringUtils.hasText(query.getSourceDomain())
                ? query.getSourceDomain().trim().toUpperCase() : null;
        long pageNum = ExpenseAllocationSupport.pageNum(query.getPageNum());
        long pageSize = ExpenseAllocationSupport.pageSize(query.getPageSize());
        var wrapper = Wrappers.<ExpenseAllocationRule>lambdaQuery()
                .eq(ExpenseAllocationRule::getCompanyId, companyId)
                .eq(ruleType != null, ExpenseAllocationRule::getRuleType, ruleType)
                .eq(ruleStatus != null, ExpenseAllocationRule::getRuleStatus, ruleStatus)
                .eq(query.getExpenseCategoryId() != null,
                        ExpenseAllocationRule::getExpenseCategoryId, query.getExpenseCategoryId())
                .eq(sourceDomain != null, ExpenseAllocationRule::getSourceDomain, sourceDomain);
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(w -> w.like(ExpenseAllocationRule::getRuleCode, keyword)
                    .or().like(ExpenseAllocationRule::getRuleName, keyword));
        }
        wrapper.orderByDesc(ExpenseAllocationRule::getCreatedAt)
                .orderByDesc(ExpenseAllocationRule::getId);
        Page<ExpenseAllocationRule> page = new Page<>(pageNum, pageSize);
        IPage<ExpenseAllocationRule> source = ruleMapper.selectPage(page, wrapper);
        if (source == null) {
            return new Page<>(pageNum, pageSize, 0);
        }
        Page<ExpenseAllocationRuleVO> result = new Page<>(source.getCurrent(), source.getSize(),
                source.getTotal());
        List<ExpenseAllocationRule> records = source.getRecords() == null
                ? List.of() : source.getRecords();
        result.setRecords(records.stream().map(this::toVO).collect(Collectors.toList()));
        return result;
    }

    @Override
    public ExpenseAllocationRuleVO detail(Long companyId, Long id) {
        Long resolvedCompanyId = ExpenseAllocationSupport.requireCompany(companyId);
        Long ruleId = ValueFormats.requireId(id, "分摊规则ID");
        return toVO(requireAccessible(resolvedCompanyId, ruleId));
    }

    @Override
    public String create(ExpenseAllocationRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_RULE_CREATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        ExpenseAllocationRule patch = buildRule(companyId, request, null);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_CREATE,
                ExpenseAllocationSupport.str(companyId),
                patch.getRuleCode(),
                patch.getRuleName(),
                patch.getRuleType(),
                ExpenseAllocationSupport.str(patch.getSourceDomain()),
                ExpenseAllocationSupport.str(patch.getExpenseCategoryId()),
                ExpenseAllocationSupport.str(patch.getAllocationBasis()),
                ExpenseAllocationSupport.str(patch.getRuleConfig()),
                ExpenseAllocationSupport.date(patch.getEffectiveFrom()),
                ExpenseAllocationSupport.date(patch.getEffectiveTo()),
                ExpenseAllocationSupport.str(patch.getRuleVersion()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        assertUnique(companyId, patch.getRuleCode(), patch.getRuleVersion(), null);
        patch.setRuleStatus(ExpenseAllocationConstants.RULE_STATUS_DRAFT);
        return String.valueOf(txService.create(patch, reason, operator, key, fingerprint));
    }

    @Override
    public void update(Long id, ExpenseAllocationRuleUpsertRequest request, String rawKey) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        OperatorContext operator = OperatorContext.current();
        Long companyId = ExpenseAllocationSupport.requireCompany(request.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), companyId);
        Long ruleId = ValueFormats.requireId(id, "分摊规则ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(request.getReason(),
                ExpenseAllocationConstants.DEFAULT_RULE_UPDATE_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String requestCode = StringUtils.hasText(request.getRuleCode())
                ? request.getRuleCode().trim().toUpperCase() : null;
        if (request.getRuleVersion() != null && request.getRuleVersion() <= 0) {
            throw new ServiceException("规则版本必须为正整数");
        }
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_UPDATE,
                ExpenseAllocationSupport.str(companyId),
                ExpenseAllocationSupport.str(ruleId),
                ExpenseAllocationSupport.str(requestCode),
                ExpenseAllocationSupport.str(request.getRuleVersion()),
                ExpenseAllocationSupport.trimToNull(request.getRuleName()),
                ExpenseAllocationSupport.upperOrNull(request.getRuleType()),
                ExpenseAllocationSupport.str(request.getExpenseCategoryId()),
                ExpenseAllocationSupport.trimToNull(request.getRuleConfig()),
                ExpenseAllocationSupport.str(request.getEffectiveFrom()),
                ExpenseAllocationSupport.str(request.getEffectiveTo()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocationRule current = requireAccessible(companyId, ruleId);
        if (!ExpenseAllocationConstants.isRuleEditable(current.getRuleStatus())) {
            throw new ServiceException("仅草稿(DRAFT)状态的分摊规则允许修改，当前状态："
                    + current.getRuleStatus());
        }
        if (requestCode != null && !requestCode.equals(current.getRuleCode())) {
            throw new ServiceException("分摊规则编码不允许修改");
        }
        if (request.getRuleVersion() != null
                && !request.getRuleVersion().equals(current.getRuleVersion())) {
            throw new ServiceException("分摊规则版本不允许修改");
        }
        ExpenseAllocationRule patch = buildRule(companyId, request, current);
        txService.update(current, patch, reason, operator, key, fingerprint);
    }

    @Override
    public void changeStatus(Long companyId, Long id, ExpenseAllocationRuleStatusRequest request,
                             String rawKey) {
        ExpenseAllocationRuleStatusRequest req = request == null
                ? new ExpenseAllocationRuleStatusRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseAllocationSupport.resolveCompany(companyId,
                req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long ruleId = ValueFormats.requireId(id, "分摊规则ID");
        String targetStatus = ExpenseAllocationSupport.normalizeRequired(req.getStatus(),
                ExpenseAllocationConstants.RULE_STATUSES, "规则状态");
        String reason = ExpenseAllocationSupport.reasonOrDefault(req.getReason(),
                ExpenseAllocationConstants.DEFAULT_RULE_STATUS_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_STATUS_CHANGE,
                ExpenseAllocationSupport.str(resolvedCompanyId),
                ExpenseAllocationSupport.str(ruleId),
                targetStatus,
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return;
        }
        ExpenseAllocationRule current = requireAccessible(resolvedCompanyId, ruleId);
        if (!ExpenseAllocationConstants.canRuleTransit(current.getRuleStatus(), targetStatus)) {
            throw new ServiceException("规则状态不允许从 " + current.getRuleStatus()
                    + " 变更为 " + targetStatus);
        }
        txService.changeStatus(current, targetStatus, reason, operator, key, fingerprint);
    }

    @Override
    public String createVersion(Long companyId, Long id, ExpenseAllocationRuleVersionRequest request,
                                String rawKey) {
        ExpenseAllocationRuleVersionRequest req = request == null
                ? new ExpenseAllocationRuleVersionRequest() : request;
        OperatorContext operator = OperatorContext.current();
        Long resolvedCompanyId = ExpenseAllocationSupport.resolveCompany(companyId,
                req.getCompanyId());
        companyScopeResolver.assertWritable(operator.getOperatorId(), resolvedCompanyId);
        Long ruleId = ValueFormats.requireId(id, "分摊规则ID");
        String reason = ExpenseAllocationSupport.reasonOrDefault(req.getReason(),
                ExpenseAllocationConstants.DEFAULT_RULE_VERSION_REASON);
        String key = idempotencyGuard.requireKey(rawKey);
        String fingerprint = RequestFingerprint.of(Arrays.asList(BIZ,
                ExpenseAllocationConstants.ACTION_NEW_VERSION,
                ExpenseAllocationSupport.str(resolvedCompanyId),
                ExpenseAllocationSupport.str(ruleId),
                ExpenseAllocationSupport.trimToNull(req.getRuleName()),
                ExpenseAllocationSupport.upperOrNull(req.getRuleType()),
                ExpenseAllocationSupport.str(req.getExpenseCategoryId()),
                ExpenseAllocationSupport.trimToNull(req.getRuleConfig()),
                ExpenseAllocationSupport.str(req.getEffectiveFrom()),
                ExpenseAllocationSupport.str(req.getEffectiveTo()),
                reason));
        Long replayed = idempotencyGuard.findReplayResult(BIZ, key, fingerprint);
        if (replayed != null) {
            return String.valueOf(replayed);
        }
        ExpenseAllocationRule current = requireAccessible(resolvedCompanyId, ruleId);
        if (!ExpenseAllocationConstants.canNewRuleVersion(current.getRuleStatus())) {
            throw new ServiceException("仅已生效(ACTIVE)或已停用(INACTIVE)的分摊规则允许升级版本，当前状态："
                    + current.getRuleStatus());
        }
        int maxVersion = maxVersion(resolvedCompanyId, current.getRuleCode());
        int newVersion = maxVersion + 1;
        assertUnique(resolvedCompanyId, current.getRuleCode(), newVersion, null);
        ExpenseAllocationRule created = copyForNewVersion(resolvedCompanyId, current, req);
        created.setRuleVersion(newVersion);
        created.setRuleStatus(ExpenseAllocationConstants.RULE_STATUS_DRAFT);
        return String.valueOf(txService.createVersion(created, reason, operator, key, fingerprint));
    }

    @Override
    public ExpenseAllocationRulePreviewVO preview(Long companyId, Long id,
                                                  ExpenseAllocationRulePreviewRequest request) {
        if (request == null) {
            throw new ServiceException("请求体不能为空");
        }
        Long resolvedCompanyId = ExpenseAllocationSupport.resolveCompany(companyId,
                request.getCompanyId());
        Long ruleId = ValueFormats.requireId(id, "分摊规则ID");
        ExpenseAllocationRule rule = requireAccessible(resolvedCompanyId, ruleId);
        BigDecimal totalAmount = ExpenseAllocationSupport.requirePositiveAmount(
                request.getTotalAmount(), "分摊总额");
        List<ExpenseAllocationPreviewItem> items = request.getItems();
        if (items == null || items.isEmpty()) {
            throw new ServiceException("分摊目标行不能为空");
        }
        if (items.size() > ExpenseAllocationConstants.MAX_PAGE_SIZE) {
            throw new ServiceException("分摊目标行过多，最多 " + ExpenseAllocationConstants.MAX_PAGE_SIZE + " 行");
        }
        int size = items.size();
        List<Long> targetCompanyIds = new ArrayList<>();
        List<Long> targetDepartmentIds = new ArrayList<>();
        List<String> targetCostCenters = new ArrayList<>();
        List<String> targetProjectCodes = new ArrayList<>();
        List<BigDecimal> basisValues = new ArrayList<>();
        List<BigDecimal> providedRatios = new ArrayList<>();
        for (ExpenseAllocationPreviewItem item : items) {
            if (item == null) {
                throw new ServiceException("分摊目标行不能为空");
            }
            targetCompanyIds.add(ValueFormats.requireId(item.getTargetCompanyId(), "承担公司ID"));
            targetDepartmentIds.add(ExpenseAllocationSupport.optionalId(
                    item.getTargetDepartmentId(), "承担部门ID"));
            targetCostCenters.add(ExpenseAllocationSupport.textOrNull(item.getTargetCostCenter(),
                    ExpenseAllocationConstants.COST_CENTER_MAX_LEN, "承担成本中心编码"));
            targetProjectCodes.add(ExpenseAllocationSupport.textOrNull(item.getTargetProjectCode(),
                    ExpenseAllocationConstants.PROJECT_CODE_MAX_LEN, "承担项目编码"));
            basisValues.add(ExpenseAllocationSupport.optionalNonNegativeAmount(
                    item.getBasisValue(), "分摊依据数值"));
            providedRatios.add(ExpenseAllocationSupport.optionalRatio(item.getRatio(), "分摊比例"));
        }
        List<BigDecimal> ratios = resolvePreviewRatios(rule, providedRatios, basisValues, size);
        BigDecimal ratioTotal = BigDecimal.ZERO;
        for (BigDecimal ratio : ratios) {
            ratioTotal = ratioTotal.add(ratio);
        }
        if (ratioTotal.compareTo(BigDecimal.ONE) != 0) {
            throw new ServiceException("分摊比例合计必须等于 1，当前合计：" + ratioTotal.toPlainString());
        }
        List<BigDecimal> amounts = new ArrayList<>();
        BigDecimal allocatedSum = BigDecimal.ZERO;
        for (int i = 0; i < size; i++) {
            if (i == size - 1) {
                amounts.add(totalAmount.subtract(allocatedSum));
            } else {
                BigDecimal amount = totalAmount.multiply(ratios.get(i))
                        .setScale(ExpenseAllocationConstants.AMOUNT_MAX_SCALE, RoundingMode.HALF_UP);
                amounts.add(amount);
                allocatedSum = allocatedSum.add(amount);
            }
        }
        BigDecimal amountTotal = BigDecimal.ZERO;
        List<ExpenseAllocationPreviewLineVO> lines = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            BigDecimal amount = amounts.get(i);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("第 " + (i + 1) + " 行分摊金额必须大于 0，请检查比例或总额");
            }
            amountTotal = amountTotal.add(amount);
            ExpenseAllocationPreviewLineVO line = new ExpenseAllocationPreviewLineVO();
            line.setLineNo(i + 1);
            line.setTargetCompanyId(ExpenseAllocationSupport.str(targetCompanyIds.get(i)));
            line.setTargetDepartmentId(ExpenseAllocationSupport.str(targetDepartmentIds.get(i)));
            line.setTargetCostCenter(targetCostCenters.get(i));
            line.setTargetProjectCode(targetProjectCodes.get(i));
            line.setRatio(ExpenseAllocationSupport.decimal(ratios.get(i)));
            line.setBasisValue(ExpenseAllocationSupport.decimal(basisValues.get(i)));
            line.setAllocatedAmount(ExpenseAllocationSupport.decimal(amount));
            lines.add(line);
        }
        if (amountTotal.compareTo(totalAmount) != 0) {
            throw new ServiceException("分摊金额合计必须等于分摊总额");
        }
        ExpenseAllocationRulePreviewVO vo = new ExpenseAllocationRulePreviewVO();
        vo.setRuleId(ValueFormats.id(rule.getId()));
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleVersion(rule.getRuleVersion());
        vo.setRuleType(rule.getRuleType());
        vo.setTotalAmount(ExpenseAllocationSupport.decimal(totalAmount));
        vo.setItemCount(size);
        vo.setRatioTotal(ExpenseAllocationSupport.decimal(ratioTotal));
        vo.setAmountTotal(ExpenseAllocationSupport.decimal(amountTotal));
        vo.setLines(lines);
        return vo;
    }

    // ------------------------------------------------------------ 内部

    private List<BigDecimal> resolvePreviewRatios(ExpenseAllocationRule rule,
                                                  List<BigDecimal> providedRatios,
                                                  List<BigDecimal> basisValues, int size) {
        String ruleType = rule.getRuleType();
        if (ExpenseAllocationConstants.RULE_TYPE_EQUAL.equals(ruleType)) {
            return equalRatios(size);
        }
        if (ExpenseAllocationConstants.RULE_TYPE_QUANTITY.equals(ruleType)
                || ExpenseAllocationConstants.RULE_TYPE_HEADCOUNT.equals(ruleType)) {
            return weightedRatios(basisValues, size);
        }
        // FIXED_RATIO / CUSTOM：优先使用请求行显式比例，全部为空时回退读取 rule_config.ratios
        boolean allNull = providedRatios.stream().allMatch(r -> r == null);
        if (allNull && ExpenseAllocationSupport.ruleConfigSupportsRatios(rule.getRuleConfig())) {
            return ExpenseAllocationSupport.configRatios(rule.getRuleConfig(), size);
        }
        List<BigDecimal> ratios = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            BigDecimal ratio = providedRatios.get(i);
            if (ratio == null) {
                throw new ServiceException("固定比例分摊必须为每个目标行提供分摊比例");
            }
            ratios.add(ratio);
        }
        return ratios;
    }

    private static List<BigDecimal> equalRatios(int size) {
        List<BigDecimal> ratios = new ArrayList<>();
        if (size == 1) {
            ratios.add(BigDecimal.ONE.setScale(ExpenseAllocationConstants.RATIO_MAX_SCALE));
            return ratios;
        }
        BigDecimal each = BigDecimal.ONE.divide(BigDecimal.valueOf(size),
                ExpenseAllocationConstants.RATIO_MAX_SCALE, RoundingMode.HALF_UP);
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < size - 1; i++) {
            ratios.add(each);
            sum = sum.add(each);
        }
        ratios.add(BigDecimal.ONE.subtract(sum));
        return ratios;
    }

    private static List<BigDecimal> weightedRatios(List<BigDecimal> basisValues, int size) {
        BigDecimal totalBasis = BigDecimal.ZERO;
        for (BigDecimal basis : basisValues) {
            if (basis == null || basis.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ServiceException("按数量/人数分摊时每个目标行必须提供大于 0 的分摊依据数值");
            }
            totalBasis = totalBasis.add(basis);
        }
        if (totalBasis.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("分摊依据数值合计必须大于 0");
        }
        List<BigDecimal> ratios = new ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < size - 1; i++) {
            BigDecimal ratio = basisValues.get(i).divide(totalBasis,
                    ExpenseAllocationConstants.RATIO_MAX_SCALE, RoundingMode.HALF_UP);
            ratios.add(ratio);
            sum = sum.add(ratio);
        }
        BigDecimal last = BigDecimal.ONE.subtract(sum);
        if (last.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("分摊比例计算结果异常，请检查分摊依据数值");
        }
        ratios.add(last);
        return ratios;
    }

    private ExpenseAllocationRule buildRule(Long companyId,
                                            ExpenseAllocationRuleUpsertRequest request,
                                            ExpenseAllocationRule current) {
        ExpenseAllocationRule rule = new ExpenseAllocationRule();
        rule.setCompanyId(companyId);
        if (current == null) {
            rule.setRuleCode(ExpenseAllocationSupport.requireText(request.getRuleCode(),
                    "分摊规则编码", ExpenseAllocationConstants.RULE_CODE_MAX_LEN).toUpperCase());
        } else {
            rule.setRuleCode(current.getRuleCode());
        }
        rule.setRuleName(ExpenseAllocationSupport.requireText(request.getRuleName(),
                "分摊规则名称", ExpenseAllocationConstants.RULE_NAME_MAX_LEN));
        rule.setRuleType(ExpenseAllocationSupport.normalizeRequired(request.getRuleType(),
                ExpenseAllocationConstants.RULE_TYPES, "分摊规则类型"));
        String sourceDomain = ExpenseAllocationSupport.textOrNull(request.getSourceDomain(),
                ExpenseAllocationConstants.SOURCE_DOMAIN_MAX_LEN, "适用来源业务域");
        rule.setSourceDomain(sourceDomain == null ? null : sourceDomain.toUpperCase());
        Long categoryId = ExpenseAllocationSupport.optionalId(request.getExpenseCategoryId(),
                "费用分类ID");
        if (categoryId != null) {
            ExpenseCategory category = categoryMapper.selectById(categoryId);
            if (category == null || !companyId.equals(category.getCompanyId())) {
                throw new ServiceException("费用分类不存在或无权访问");
            }
        }
        rule.setExpenseCategoryId(categoryId);
        rule.setAllocationBasis(ExpenseAllocationSupport.textOrNull(request.getAllocationBasis(),
                ExpenseAllocationConstants.ALLOCATION_BASIS_MAX_LEN, "分摊依据"));
        rule.setRuleConfig(ExpenseAllocationSupport.normalizeJsonOrNull(request.getRuleConfig(),
                "分摊规则配置"));
        LocalDate effectiveFrom = request.getEffectiveFrom();
        if (effectiveFrom == null) {
            throw new ServiceException("生效日期不能为空");
        }
        LocalDate effectiveTo = request.getEffectiveTo();
        if (effectiveTo != null && effectiveFrom.isAfter(effectiveTo)) {
            throw new ServiceException("生效日期不能晚于失效日期");
        }
        rule.setEffectiveFrom(effectiveFrom);
        rule.setEffectiveTo(effectiveTo);
        if (current == null) {
            Integer version = request.getRuleVersion();
            if (version == null) {
                version = ExpenseAllocationConstants.DEFAULT_RULE_VERSION;
            } else if (version <= 0) {
                throw new ServiceException("规则版本必须为正整数");
            }
            rule.setRuleVersion(version);
        } else {
            rule.setRuleVersion(current.getRuleVersion());
        }
        return rule;
    }

    private ExpenseAllocationRule copyForNewVersion(Long companyId, ExpenseAllocationRule current,
                                                    ExpenseAllocationRuleVersionRequest req) {
        ExpenseAllocationRule created = new ExpenseAllocationRule();
        created.setCompanyId(companyId);
        created.setRuleCode(current.getRuleCode());
        String ruleName = StringUtils.hasText(req.getRuleName())
                ? ExpenseAllocationSupport.requireText(req.getRuleName(), "分摊规则名称",
                        ExpenseAllocationConstants.RULE_NAME_MAX_LEN) : current.getRuleName();
        created.setRuleName(ruleName);
        String ruleType = StringUtils.hasText(req.getRuleType())
                ? ExpenseAllocationSupport.normalizeRequired(req.getRuleType(),
                        ExpenseAllocationConstants.RULE_TYPES, "分摊规则类型") : current.getRuleType();
        created.setRuleType(ruleType);
        if (StringUtils.hasText(req.getSourceDomain())) {
            created.setSourceDomain(req.getSourceDomain().trim().toUpperCase());
        } else {
            created.setSourceDomain(current.getSourceDomain());
        }
        if (req.getExpenseCategoryId() != null) {
            Long categoryId = ExpenseAllocationSupport.optionalId(req.getExpenseCategoryId(),
                    "费用分类ID");
            ExpenseCategory category = categoryMapper.selectById(categoryId);
            if (category == null || !companyId.equals(category.getCompanyId())) {
                throw new ServiceException("费用分类不存在或无权访问");
            }
            created.setExpenseCategoryId(categoryId);
        } else {
            created.setExpenseCategoryId(current.getExpenseCategoryId());
        }
        created.setAllocationBasis(StringUtils.hasText(req.getAllocationBasis())
                ? ExpenseAllocationSupport.textOrNull(req.getAllocationBasis(),
                        ExpenseAllocationConstants.ALLOCATION_BASIS_MAX_LEN, "分摊依据")
                : current.getAllocationBasis());
        created.setRuleConfig(StringUtils.hasText(req.getRuleConfig())
                ? ExpenseAllocationSupport.normalizeJsonOrNull(req.getRuleConfig(), "分摊规则配置")
                : current.getRuleConfig());
        LocalDate effectiveFrom = req.getEffectiveFrom() != null
                ? req.getEffectiveFrom() : current.getEffectiveFrom();
        LocalDate effectiveTo = req.getEffectiveTo() != null
                ? req.getEffectiveTo() : current.getEffectiveTo();
        if (effectiveFrom == null) {
            throw new ServiceException("生效日期不能为空");
        }
        if (effectiveTo != null && effectiveFrom.isAfter(effectiveTo)) {
            throw new ServiceException("生效日期不能晚于失效日期");
        }
        created.setEffectiveFrom(effectiveFrom);
        created.setEffectiveTo(effectiveTo);
        return created;
    }

    private void assertUnique(Long companyId, String ruleCode, Integer ruleVersion, Long excludeId) {
        var wrapper = Wrappers.<ExpenseAllocationRule>lambdaQuery()
                .eq(ExpenseAllocationRule::getCompanyId, companyId)
                .eq(ExpenseAllocationRule::getRuleCode, ruleCode)
                .eq(ExpenseAllocationRule::getRuleVersion, ruleVersion);
        if (excludeId != null) {
            wrapper.ne(ExpenseAllocationRule::getId, excludeId);
        }
        Long count = ruleMapper.selectCount(wrapper);
        if (count != null && count > 0L) {
            throw new ServiceException("费用分摊规则编码及版本已存在");
        }
    }

    private int maxVersion(Long companyId, String ruleCode) {
        List<ExpenseAllocationRule> rules = ruleMapper.selectList(
                Wrappers.<ExpenseAllocationRule>lambdaQuery()
                        .eq(ExpenseAllocationRule::getCompanyId, companyId)
                        .eq(ExpenseAllocationRule::getRuleCode, ruleCode));
        int max = 0;
        if (rules != null) {
            for (ExpenseAllocationRule rule : rules) {
                int version = rule.getRuleVersion() == null ? 0 : rule.getRuleVersion();
                if (version > max) {
                    max = version;
                }
            }
        }
        return max;
    }

    private ExpenseAllocationRule requireAccessible(Long companyId, Long ruleId) {
        ExpenseAllocationRule rule = ruleMapper.selectById(ruleId);
        if (rule == null || !companyId.equals(rule.getCompanyId())) {
            throw new ServiceException("费用分摊规则不存在或无权访问");
        }
        return rule;
    }

    private ExpenseAllocationRuleVO toVO(ExpenseAllocationRule rule) {
        ExpenseAllocationRuleVO vo = new ExpenseAllocationRuleVO();
        vo.setId(ValueFormats.id(rule.getId()));
        vo.setCompanyId(ValueFormats.id(rule.getCompanyId()));
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleName(rule.getRuleName());
        vo.setRuleType(rule.getRuleType());
        vo.setSourceDomain(rule.getSourceDomain());
        vo.setExpenseCategoryId(ValueFormats.id(rule.getExpenseCategoryId()));
        vo.setAllocationBasis(rule.getAllocationBasis());
        vo.setRuleConfig(rule.getRuleConfig());
        vo.setEffectiveFrom(ExpenseAllocationSupport.date(rule.getEffectiveFrom()));
        vo.setEffectiveTo(ExpenseAllocationSupport.date(rule.getEffectiveTo()));
        vo.setRuleStatus(rule.getRuleStatus());
        vo.setRuleVersion(rule.getRuleVersion());
        vo.setCreatedBy(ValueFormats.id(rule.getCreatedBy()));
        vo.setCreatedAt(ExpenseAllocationSupport.dateTime(rule.getCreatedAt()));
        vo.setUpdatedAt(ExpenseAllocationSupport.dateTime(rule.getUpdatedAt()));
        return vo;
    }
}
