package com.bory.scm.supplier.admission.service.impl;

import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.RULE_STATUS_ACTIVE;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.RULE_STATUS_DRAFT;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.RULE_STATUS_INACTIVE;
import static com.bory.scm.supplier.admission.constants.ScmSupplierAdmissionConstants.RULE_STATUSES;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_DIMENSIONS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_STATUS_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRule;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleScope;
import com.bory.scm.supplier.admission.domain.ScmSupplierAdmissionRuleStep;
import com.bory.scm.supplier.admission.dto.ScmSupplierAdmissionDtos;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleScopeMapper;
import com.bory.scm.supplier.admission.mapper.ScmSupplierAdmissionRuleStepMapper;
import com.bory.scm.supplier.admission.service.IScmSupplierAdmissionRuleService;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.RuleDetailVO;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.RuleScopeVO;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.RuleStepVO;
import com.bory.scm.supplier.admission.vo.ScmSupplierAdmissionVOs.RuleVO;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;

@Service
public class ScmSupplierAdmissionRuleServiceImpl implements IScmSupplierAdmissionRuleService
{
    private final ScmSupplierAdmissionRuleMapper ruleMapper;
    private final ScmSupplierAdmissionRuleScopeMapper scopeMapper;
    private final ScmSupplierAdmissionRuleStepMapper stepMapper;
    private final ScmSupplierCategoryMapper categoryMapper;

    public ScmSupplierAdmissionRuleServiceImpl(ScmSupplierAdmissionRuleMapper ruleMapper,
            ScmSupplierAdmissionRuleScopeMapper scopeMapper,
            ScmSupplierAdmissionRuleStepMapper stepMapper,
            ScmSupplierCategoryMapper categoryMapper)
    {
        this.ruleMapper = ruleMapper;
        this.scopeMapper = scopeMapper;
        this.stepMapper = stepMapper;
        this.categoryMapper = categoryMapper;
    }

    @Override
    public IPage<RuleVO> page(Page<ScmSupplierAdmissionRule> page, ScmSupplierAdmissionDtos.RuleQuery query)
    {
        ScmSupplierAdmissionDtos.RuleQuery q = query == null ? new ScmSupplierAdmissionDtos.RuleQuery() : query;
        LambdaQueryWrapper<ScmSupplierAdmissionRule> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierAdmissionRule::getRuleCode, keyword)
                    .or().like(ScmSupplierAdmissionRule::getRuleName, keyword));
        }
        String ruleCode = upperOrNull(q.getRuleCode());
        if (ruleCode != null)
        {
            wrapper.like(ScmSupplierAdmissionRule::getRuleCode, ruleCode);
        }
        String ruleStatus = optionalOneOf(upperOrNull(q.getRuleStatus()), RULE_STATUSES, "规则状态");
        if (ruleStatus != null)
        {
            wrapper.eq(ScmSupplierAdmissionRule::getRuleStatus, ruleStatus);
        }
        wrapper.orderByDesc(ScmSupplierAdmissionRule::getCreatedAt);
        IPage<ScmSupplierAdmissionRule> result = ruleMapper.selectPage(page, wrapper);
        Page<RuleVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(RuleVO::from).toList());
        return voPage;
    }

    @Override
    public RuleDetailVO detail(Long ruleId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("准入规则ID不能为空");
        }
        ScmSupplierAdmissionRule rule = ruleMapper.selectById(ruleId);
        if (rule == null)
        {
            throw new ServiceException("准入规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return detailOf(rule, scopeMapper.selectByRuleId(ruleId), stepMapper.selectByRuleId(ruleId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO create(ScmSupplierAdmissionDtos.RuleSaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("准入规则不能为空");
        }
        String ruleCode = requireRuleCode(request.ruleCode());
        String ruleName = requireRuleName(request.ruleName());
        LocalDateTime effectiveAt = requireEffectiveAt(request.effectiveAt());
        LocalDateTime expireAt = validateExpireAt(effectiveAt, request.expireAt());
        int maxReviewLevel = validateMaxReviewLevel(request.maxReviewLevel());
        List<NormalizedScope> scopes = validateScopes(request.scopes());
        List<NormalizedStep> steps = validateSteps(request.steps(), maxReviewLevel);

        LocalDateTime now = LocalDateTime.now();
        ScmSupplierAdmissionRule rule = new ScmSupplierAdmissionRule();
        rule.setId(IdWorker.getId());
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        Integer maxVersion = ruleMapper.selectMaxVersionNoByRuleCode(ruleCode);
        rule.setVersionNo(maxVersion == null ? 1 : maxVersion + 1);
        rule.setRuleStatus(RULE_STATUS_DRAFT);
        rule.setEffectiveAt(effectiveAt);
        rule.setExpireAt(expireAt);
        rule.setMaxReviewLevel(maxReviewLevel);
        rule.setCreatedAt(now);
        try
        {
            ruleMapper.insert(rule);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("准入规则版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        List<ScmSupplierAdmissionRuleScope> savedScopes = insertScopes(rule.getId(), scopes, now);
        List<ScmSupplierAdmissionRuleStep> savedSteps = insertSteps(rule.getId(), steps, now);
        return detailOf(rule, savedScopes, savedSteps);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO update(Long ruleId, ScmSupplierAdmissionDtos.RuleSaveRequest request, Long operatorId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("准入规则ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("准入规则不能为空");
        }
        ScmSupplierAdmissionRule existing = ruleMapper.selectByIdForUpdate(ruleId);
        if (existing == null)
        {
            throw new ServiceException("准入规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!RULE_STATUS_DRAFT.equals(existing.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的准入规则允许修改");
        }
        requireRuleCode(request.ruleCode());
        String ruleName = requireRuleName(request.ruleName());
        LocalDateTime effectiveAt = requireEffectiveAt(request.effectiveAt());
        LocalDateTime expireAt = validateExpireAt(effectiveAt, request.expireAt());
        int maxReviewLevel = validateMaxReviewLevel(request.maxReviewLevel());
        List<NormalizedScope> scopes = validateScopes(request.scopes());
        List<NormalizedStep> steps = validateSteps(request.steps(), maxReviewLevel);

        LocalDateTime now = LocalDateTime.now();
        existing.setRuleName(ruleName);
        existing.setEffectiveAt(effectiveAt);
        existing.setExpireAt(expireAt);
        existing.setMaxReviewLevel(maxReviewLevel);
        try
        {
            ruleMapper.updateById(existing);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("准入规则版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        scopeMapper.delete(new LambdaQueryWrapper<ScmSupplierAdmissionRuleScope>()
                .eq(ScmSupplierAdmissionRuleScope::getRuleId, ruleId));
        stepMapper.delete(new LambdaQueryWrapper<ScmSupplierAdmissionRuleStep>()
                .eq(ScmSupplierAdmissionRuleStep::getRuleId, ruleId));
        List<ScmSupplierAdmissionRuleScope> savedScopes = insertScopes(ruleId, scopes, now);
        List<ScmSupplierAdmissionRuleStep> savedSteps = insertSteps(ruleId, steps, now);
        return detailOf(existing, savedScopes, savedSteps);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO activate(Long ruleId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("准入规则ID不能为空");
        }
        ScmSupplierAdmissionRule rule = ruleMapper.selectByIdForUpdate(ruleId);
        if (rule == null)
        {
            throw new ServiceException("准入规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!RULE_STATUS_DRAFT.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的准入规则允许启用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (rule.getExpireAt() != null && !rule.getExpireAt().isAfter(now))
        {
            throw new ServiceException("准入规则已过期，不能启用");
        }
        List<ScmSupplierAdmissionRuleScope> scopes = nullToEmpty(scopeMapper.selectByRuleId(ruleId));
        List<ScmSupplierAdmissionRuleStep> steps = nullToEmpty(stepMapper.selectByRuleId(ruleId));
        List<ScmSupplierAdmissionRule> activeRules = nullToEmpty(ruleMapper.selectActiveRules());
        for (ScmSupplierAdmissionRule other : activeRules)
        {
            if (other == null || Objects.equals(other.getId(), rule.getId()))
            {
                continue;
            }
            if (!RULE_STATUS_ACTIVE.equals(other.getRuleStatus()))
            {
                continue;
            }
            if (Objects.equals(other.getRuleCode(), rule.getRuleCode()))
            {
                continue;
            }
            if (!timeWindowOverlaps(rule, other))
            {
                continue;
            }
            List<ScmSupplierAdmissionRuleScope> otherScopes = nullToEmpty(scopeMapper.selectByRuleId(other.getId()));
            if (scopesConflict(scopes, otherScopes))
            {
                throw new ServiceException("准入规则范围与其他启用中的规则冲突：" + other.getRuleCode(),
                        HttpStatus.CONFLICT);
            }
        }
        ruleMapper.deactivateOtherActive(rule.getRuleCode(), rule.getId());
        rule.setRuleStatus(RULE_STATUS_ACTIVE);
        ruleMapper.updateById(rule);
        return detailOf(rule, scopes, steps);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO deactivate(Long ruleId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("准入规则ID不能为空");
        }
        ScmSupplierAdmissionRule rule = ruleMapper.selectByIdForUpdate(ruleId);
        if (rule == null)
        {
            throw new ServiceException("准入规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!RULE_STATUS_ACTIVE.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅启用中的准入规则允许停用");
        }
        rule.setRuleStatus(RULE_STATUS_INACTIVE);
        ruleMapper.updateById(rule);
        return detailOf(rule, nullToEmpty(scopeMapper.selectByRuleId(ruleId)),
                nullToEmpty(stepMapper.selectByRuleId(ruleId)));
    }

    private RuleDetailVO detailOf(ScmSupplierAdmissionRule rule, List<ScmSupplierAdmissionRuleScope> scopes,
            List<ScmSupplierAdmissionRuleStep> steps)
    {
        return new RuleDetailVO(RuleVO.from(rule),
                scopes.stream().map(RuleScopeVO::from).toList(),
                steps.stream().map(RuleStepVO::from).toList());
    }

    private List<ScmSupplierAdmissionRuleScope> insertScopes(Long ruleId, List<NormalizedScope> scopes,
            LocalDateTime now)
    {
        List<ScmSupplierAdmissionRuleScope> saved = new ArrayList<>();
        for (NormalizedScope scope : scopes)
        {
            ScmSupplierAdmissionRuleScope entity = new ScmSupplierAdmissionRuleScope();
            entity.setId(IdWorker.getId());
            entity.setRuleId(ruleId);
            entity.setCategoryDimension(scope.categoryDimension);
            entity.setCategoryId(scope.categoryId);
            entity.setBusinessScopeCode(scope.businessScopeCode);
            entity.setMaterialCategoryId(scope.materialCategoryId);
            entity.setIsExclude(scope.isExclude);
            entity.setCreatedAt(now);
            scopeMapper.insert(entity);
            saved.add(entity);
        }
        return saved;
    }

    private List<ScmSupplierAdmissionRuleStep> insertSteps(Long ruleId, List<NormalizedStep> steps,
            LocalDateTime now)
    {
        List<ScmSupplierAdmissionRuleStep> saved = new ArrayList<>();
        for (NormalizedStep step : steps)
        {
            ScmSupplierAdmissionRuleStep entity = new ScmSupplierAdmissionRuleStep();
            entity.setId(IdWorker.getId());
            entity.setRuleId(ruleId);
            entity.setStepNo(step.stepNo);
            entity.setDepartmentId(step.departmentId);
            entity.setPermissionCode(step.permissionCode);
            entity.setRequiredFlag(step.requiredFlag);
            entity.setCreatedAt(now);
            stepMapper.insert(entity);
            saved.add(entity);
        }
        return saved;
    }

    private String requireRuleCode(String raw)
    {
        String code = upperOrNull(raw);
        if (code == null)
        {
            throw new ServiceException("规则编码不能为空");
        }
        return code;
    }

    private String requireRuleName(String raw)
    {
        String name = trimToNull(raw);
        if (name == null)
        {
            throw new ServiceException("规则名称不能为空");
        }
        return name;
    }

    private LocalDateTime requireEffectiveAt(LocalDateTime effectiveAt)
    {
        if (effectiveAt == null)
        {
            throw new ServiceException("生效时间不能为空");
        }
        return effectiveAt;
    }

    private LocalDateTime validateExpireAt(LocalDateTime effectiveAt, LocalDateTime expireAt)
    {
        if (expireAt != null && !expireAt.isAfter(effectiveAt))
        {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        return expireAt;
    }

    private int validateMaxReviewLevel(Integer maxReviewLevel)
    {
        if (maxReviewLevel == null
                || (maxReviewLevel != 1 && maxReviewLevel != com.bory.scm.supplier.admission.constants
                        .ScmSupplierAdmissionConstants.MAX_REVIEW_LEVEL_LIMIT))
        {
            throw new ServiceException("最大审核层级只能是1或2");
        }
        return maxReviewLevel;
    }

    private List<NormalizedScope> validateScopes(List<ScmSupplierAdmissionDtos.RuleScopeInput> inputs)
    {
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("准入规则适用范围不能为空");
        }
        List<NormalizedScope> normalized = new ArrayList<>();
        Set<Long> categoryIds = new LinkedHashSet<>();
        Set<String> seen = new HashSet<>();
        for (ScmSupplierAdmissionDtos.RuleScopeInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("准入规则适用范围不能为空");
            }
            String rawDimension = upperOrNull(input.categoryDimension());
            if (rawDimension == null)
            {
                throw new ServiceException("分类维度不能为空");
            }
            String dimension = requireOneOf(rawDimension, CATEGORY_DIMENSIONS, "分类维度");
            if (input.categoryId() == null)
            {
                throw new ServiceException("分类ID不能为空");
            }
            String businessScopeCode = upperOrNull(input.businessScopeCode());
            int isExclude = requireFlag(input.isExclude(), "是否排除", 0);
            String key = String.join("|",
                    dimension, String.valueOf(input.categoryId()),
                    businessScopeCode == null ? "*" : businessScopeCode,
                    input.materialCategoryId() == null ? "*" : String.valueOf(input.materialCategoryId()),
                    String.valueOf(isExclude));
            if (!seen.add(key))
            {
                throw new ServiceException("准入规则适用范围不能重复");
            }
            categoryIds.add(input.categoryId());
            normalized.add(new NormalizedScope(dimension, input.categoryId(), businessScopeCode,
                    input.materialCategoryId(), isExclude));
        }
        Map<Long, ScmSupplierCategory> categoryMap = loadCategories(categoryIds);
        for (NormalizedScope scope : normalized)
        {
            ScmSupplierCategory category = categoryMap.get(scope.categoryId);
            if (category == null)
            {
                throw new ServiceException("供应商分类不存在：" + scope.categoryId);
            }
            if (!scope.categoryDimension.equals(upperOrNull(category.getCategoryDimension())))
            {
                throw new ServiceException("分类维度与供应商分类不一致：" + scope.categoryId);
            }
            if (!CATEGORY_STATUS_ACTIVE.equals(category.getStatus()))
            {
                throw new ServiceException("供应商分类已停用：" + category.getCategoryName());
            }
        }
        return normalized;
    }

    private Map<Long, ScmSupplierCategory> loadCategories(Collection<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return Map.of();
        }
        List<ScmSupplierCategory> rows = categoryMapper.selectBatchIds(ids);
        if (rows == null || rows.isEmpty())
        {
            return Map.of();
        }
        return rows.stream().collect(Collectors.toMap(ScmSupplierCategory::getId, c -> c, (a, b) -> a));
    }

    private List<NormalizedStep> validateSteps(List<ScmSupplierAdmissionDtos.RuleStepInput> inputs,
            int maxReviewLevel)
    {
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("准入审核环节不能为空");
        }
        if (inputs.size() > maxReviewLevel)
        {
            throw new ServiceException("审核环节数量不能超过最大审核层级");
        }
        List<NormalizedStep> normalized = new ArrayList<>();
        Set<Integer> stepNos = new HashSet<>();
        for (ScmSupplierAdmissionDtos.RuleStepInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("准入审核环节不能为空");
            }
            Integer stepNo = input.stepNo();
            if (stepNo == null)
            {
                throw new ServiceException("审核层级不能为空");
            }
            if (!stepNos.add(stepNo))
            {
                throw new ServiceException("审核层级不能重复");
            }
            String permissionCode = trimToNull(input.permissionCode());
            if (permissionCode == null)
            {
                throw new ServiceException("审核权限编码不能为空");
            }
            int requiredFlag = requireFlag(input.requiredFlag(), "是否必审", 1);
            normalized.add(new NormalizedStep(stepNo, input.departmentId(), permissionCode, requiredFlag));
        }
        List<NormalizedStep> sorted = normalized.stream()
                .sorted(Comparator.comparingInt(s -> s.stepNo))
                .toList();
        for (int i = 0; i < sorted.size(); i++)
        {
            if (sorted.get(i).stepNo != i + 1)
            {
                throw new ServiceException("审核层级必须从1开始且连续");
            }
        }
        return sorted;
    }

    private boolean timeWindowOverlaps(ScmSupplierAdmissionRule a, ScmSupplierAdmissionRule b)
    {
        LocalDateTime aStart = a.getEffectiveAt();
        LocalDateTime aEnd = a.getExpireAt();
        LocalDateTime bStart = b.getEffectiveAt();
        LocalDateTime bEnd = b.getExpireAt();
        boolean aBeforeBEnd = bEnd == null || aStart == null || aStart.isBefore(bEnd);
        boolean bBeforeAEnd = aEnd == null || bStart == null || bStart.isBefore(aEnd);
        return aBeforeBEnd && bBeforeAEnd;
    }

    private boolean scopesConflict(List<ScmSupplierAdmissionRuleScope> current,
            List<ScmSupplierAdmissionRuleScope> other)
    {
        for (ScmSupplierAdmissionRuleScope a : current)
        {
            if (a == null || isExcluded(a))
            {
                continue;
            }
            for (ScmSupplierAdmissionRuleScope b : other)
            {
                if (b == null || isExcluded(b))
                {
                    continue;
                }
                if (a.getCategoryId() == null || !Objects.equals(a.getCategoryId(), b.getCategoryId()))
                {
                    continue;
                }
                if (!Objects.equals(upperOrNull(a.getCategoryDimension()), upperOrNull(b.getCategoryDimension())))
                {
                    continue;
                }
                if (!wildcardOrEqual(a.getBusinessScopeCode(), b.getBusinessScopeCode()))
                {
                    continue;
                }
                if (!wildcardOrEqual(a.getMaterialCategoryId(), b.getMaterialCategoryId()))
                {
                    continue;
                }
                return true;
            }
        }
        return false;
    }

    private boolean isExcluded(ScmSupplierAdmissionRuleScope scope)
    {
        return scope.getIsExclude() != null && scope.getIsExclude() == 1;
    }

    private boolean wildcardOrEqual(String a, String b)
    {
        if (a == null || b == null)
        {
            return true;
        }
        return upperOrNull(a) == null || upperOrNull(b) == null || upperOrNull(a).equals(upperOrNull(b));
    }

    private boolean wildcardOrEqual(Long a, Long b)
    {
        return a == null || b == null || Objects.equals(a, b);
    }

    private static <T> List<T> nullToEmpty(List<T> list)
    {
        return list == null ? List.of() : list;
    }

    private record NormalizedScope(String categoryDimension, Long categoryId, String businessScopeCode,
            Long materialCategoryId, int isExclude)
    {
    }

    private record NormalizedStep(int stepNo, Long departmentId, String permissionCode, int requiredFlag)
    {
    }
}
