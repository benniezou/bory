package com.bory.scm.supplier.qualification.service.impl;

import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_DIMENSIONS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.CATEGORY_STATUS_ACTIVE;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.RISK_LEVELS;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.optionalOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireFlag;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.requireOneOf;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.trimToNull;
import static com.bory.scm.supplier.master.constants.ScmSupplierConstants.upperOrNull;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.EXPIRY_ACTIONS;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.EXPIRY_ACTION_WARNING_ONLY;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.OWNER_TYPES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.RULE_STATUSES;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.RULE_STATUS_ACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.RULE_STATUS_DRAFT;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.RULE_STATUS_INACTIVE;
import static com.bory.scm.supplier.qualification.constants.ScmSupplierQualificationConstants.TYPE_STATUS_ACTIVE;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.mapper.ScmSupplierCategoryMapper;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRule;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationRuleScope;
import com.bory.scm.supplier.qualification.domain.ScmSupplierQualificationType;
import com.bory.scm.supplier.qualification.dto.ScmSupplierQualificationDtos;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationRuleMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationRuleScopeMapper;
import com.bory.scm.supplier.qualification.mapper.ScmSupplierQualificationTypeMapper;
import com.bory.scm.supplier.qualification.service.IScmSupplierQualificationRuleService;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.RuleDetailVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.RuleScopeVO;
import com.bory.scm.supplier.qualification.vo.ScmSupplierQualificationVOs.RuleVO;

@Service
public class ScmSupplierQualificationRuleServiceImpl implements IScmSupplierQualificationRuleService
{
    private final ScmSupplierQualificationRuleMapper ruleMapper;
    private final ScmSupplierQualificationRuleScopeMapper scopeMapper;
    private final ScmSupplierQualificationTypeMapper typeMapper;
    private final ScmSupplierCategoryMapper categoryMapper;

    public ScmSupplierQualificationRuleServiceImpl(ScmSupplierQualificationRuleMapper ruleMapper,
            ScmSupplierQualificationRuleScopeMapper scopeMapper,
            ScmSupplierQualificationTypeMapper typeMapper, ScmSupplierCategoryMapper categoryMapper)
    {
        this.ruleMapper = ruleMapper;
        this.scopeMapper = scopeMapper;
        this.typeMapper = typeMapper;
        this.categoryMapper = categoryMapper;
    }

    @Override
    public IPage<RuleVO> page(Page<ScmSupplierQualificationRule> page,
            ScmSupplierQualificationDtos.RuleQuery query)
    {
        ScmSupplierQualificationDtos.RuleQuery q = query == null
                ? new ScmSupplierQualificationDtos.RuleQuery() : query;
        LambdaQueryWrapper<ScmSupplierQualificationRule> wrapper = new LambdaQueryWrapper<>();
        String keyword = trimToNull(q.getKeyword());
        if (keyword != null)
        {
            wrapper.and(w -> w.like(ScmSupplierQualificationRule::getRuleCode, keyword)
                    .or().like(ScmSupplierQualificationRule::getRuleName, keyword));
        }
        String ruleCode = upperOrNull(q.getRuleCode());
        if (ruleCode != null)
        {
            wrapper.like(ScmSupplierQualificationRule::getRuleCode, ruleCode);
        }
        String status = optionalOneOf(upperOrNull(q.getRuleStatus()), RULE_STATUSES, "规则状态");
        if (status != null)
        {
            wrapper.eq(ScmSupplierQualificationRule::getRuleStatus, status);
        }
        wrapper.orderByDesc(ScmSupplierQualificationRule::getCreatedAt)
                .orderByDesc(ScmSupplierQualificationRule::getId);
        IPage<ScmSupplierQualificationRule> result = ruleMapper.selectPage(page, wrapper);
        Page<RuleVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(RuleVO::from).toList());
        return voPage;
    }

    @Override
    public RuleDetailVO detail(Long ruleId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("资质规则ID不能为空");
        }
        ScmSupplierQualificationRule rule = ruleMapper.selectById(ruleId);
        if (rule == null)
        {
            throw new ServiceException("资质规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        return detailOf(rule, nullToEmpty(scopeMapper.selectByRuleId(ruleId)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO create(ScmSupplierQualificationDtos.RuleSaveRequest request, Long operatorId)
    {
        if (request == null)
        {
            throw new ServiceException("资质规则不能为空");
        }
        if (operatorId == null)
        {
            throw new ServiceException("资质规则创建人不能为空");
        }
        NormalizedRule normalized = validateRule(request);
        LocalDateTime now = LocalDateTime.now();
        ScmSupplierQualificationRule rule = new ScmSupplierQualificationRule();
        rule.setId(IdWorker.getId());
        rule.setRuleCode(normalized.ruleCode);
        rule.setRuleName(normalized.ruleName);
        Integer maxVersion = ruleMapper.selectMaxVersionNoByRuleCode(normalized.ruleCode);
        rule.setVersionNo(maxVersion == null ? 1 : maxVersion + 1);
        rule.setRuleStatus(RULE_STATUS_DRAFT);
        rule.setEffectiveAt(normalized.effectiveAt);
        rule.setExpireAt(normalized.expireAt);
        rule.setPriority(normalized.priority);
        rule.setDescription(normalized.description);
        rule.setCreatedBy(operatorId);
        rule.setCreatedAt(now);
        try
        {
            ruleMapper.insert(rule);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质规则版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        List<ScmSupplierQualificationRuleScope> savedScopes = insertScopes(rule.getId(), normalized.scopes, now);
        return detailOf(rule, savedScopes);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO update(Long ruleId, ScmSupplierQualificationDtos.RuleSaveRequest request,
            Long operatorId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("资质规则ID不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("资质规则不能为空");
        }
        ScmSupplierQualificationRule existing = ruleMapper.selectByIdForUpdate(ruleId);
        if (existing == null)
        {
            throw new ServiceException("资质规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!RULE_STATUS_DRAFT.equals(existing.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的资质规则允许修改");
        }
        String requestedCode = requireRuleCode(request.ruleCode());
        if (!Objects.equals(requestedCode, existing.getRuleCode()))
        {
            throw new ServiceException("规则编码不允许修改");
        }
        NormalizedRule normalized = validateRule(request);
        existing.setRuleName(normalized.ruleName);
        existing.setEffectiveAt(normalized.effectiveAt);
        existing.setExpireAt(normalized.expireAt);
        existing.setPriority(normalized.priority);
        existing.setDescription(normalized.description);
        try
        {
            ruleMapper.updateById(existing);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("资质规则版本冲突，请刷新后重试", HttpStatus.CONFLICT);
        }
        scopeMapper.delete(new LambdaQueryWrapper<ScmSupplierQualificationRuleScope>()
                .eq(ScmSupplierQualificationRuleScope::getRuleId, ruleId));
        List<ScmSupplierQualificationRuleScope> savedScopes = insertScopes(ruleId, normalized.scopes,
                LocalDateTime.now());
        return detailOf(existing, savedScopes);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO activate(Long ruleId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("资质规则ID不能为空");
        }
        ScmSupplierQualificationRule rule = ruleMapper.selectByIdForUpdate(ruleId);
        if (rule == null)
        {
            throw new ServiceException("资质规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!RULE_STATUS_DRAFT.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的资质规则允许启用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (rule.getExpireAt() != null && !rule.getExpireAt().isAfter(now))
        {
            throw new ServiceException("资质规则已过期，不能启用");
        }
        List<ScmSupplierQualificationRuleScope> scopes = nullToEmpty(scopeMapper.selectByRuleId(ruleId));
        if (scopes.isEmpty())
        {
            throw new ServiceException("资质规则适用范围不能为空");
        }
        validateStoredScopes(scopes);
        ruleMapper.deactivateOtherActive(rule.getRuleCode(), rule.getId());
        rule.setRuleStatus(RULE_STATUS_ACTIVE);
        ruleMapper.updateById(rule);
        return detailOf(rule, scopes);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RuleDetailVO deactivate(Long ruleId)
    {
        if (ruleId == null)
        {
            throw new ServiceException("资质规则ID不能为空");
        }
        ScmSupplierQualificationRule rule = ruleMapper.selectByIdForUpdate(ruleId);
        if (rule == null)
        {
            throw new ServiceException("资质规则不存在或已清理", HttpStatus.NOT_FOUND);
        }
        if (!RULE_STATUS_ACTIVE.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅启用中的资质规则允许停用");
        }
        rule.setRuleStatus(RULE_STATUS_INACTIVE);
        ruleMapper.updateById(rule);
        return detailOf(rule, nullToEmpty(scopeMapper.selectByRuleId(ruleId)));
    }

    private void validateStoredScopes(List<ScmSupplierQualificationRuleScope> scopes)
    {
        Set<Long> typeIds = new LinkedHashSet<>();
        for (ScmSupplierQualificationRuleScope scope : scopes)
        {
            if (scope == null || scope.getQualificationTypeId() == null)
            {
                throw new ServiceException("资质类型ID不能为空");
            }
            String ownerType = requireOneOf(upperOrNull(scope.getOwnerType()), OWNER_TYPES,
                    "资质归属主体类型");
            scope.setOwnerType(ownerType);
            typeIds.add(scope.getQualificationTypeId());
        }
        Map<Long, ScmSupplierQualificationType> typeMap = loadTypes(typeIds);
        for (ScmSupplierQualificationRuleScope scope : scopes)
        {
            ScmSupplierQualificationType type = typeMap.get(scope.getQualificationTypeId());
            if (type == null)
            {
                throw new ServiceException("资质类型不存在：" + scope.getQualificationTypeId());
            }
            if (!TYPE_STATUS_ACTIVE.equals(type.getStatus()))
            {
                throw new ServiceException("资质类型已停用：" + scope.getQualificationTypeId());
            }
            if (!Objects.equals(scope.getOwnerType(), type.getOwnerType()))
            {
                throw new ServiceException("资质类型归属主体类型不匹配：" + scope.getQualificationTypeId());
            }
        }
    }

    private NormalizedRule validateRule(ScmSupplierQualificationDtos.RuleSaveRequest request)
    {
        String ruleCode = requireRuleCode(request.ruleCode());
        String ruleName = trimToNull(request.ruleName());
        if (ruleName == null)
        {
            throw new ServiceException("规则名称不能为空");
        }
        if (request.effectiveAt() == null)
        {
            throw new ServiceException("生效时间不能为空");
        }
        LocalDateTime effectiveAt = request.effectiveAt();
        LocalDateTime expireAt = request.expireAt();
        if (expireAt != null && !expireAt.isAfter(effectiveAt))
        {
            throw new ServiceException("失效时间必须晚于生效时间");
        }
        int priority = request.priority() == null ? 100 : request.priority();
        if (priority < 0)
        {
            throw new ServiceException("优先级不能小于0");
        }
        String description = trimToNull(request.description());
        List<NormalizedScope> scopes = validateScopes(request.scopes());
        return new NormalizedRule(ruleCode, ruleName, effectiveAt, expireAt, priority, description, scopes);
    }

    private List<NormalizedScope> validateScopes(
            List<ScmSupplierQualificationDtos.RuleScopeInput> inputs)
    {
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("资质规则适用范围不能为空");
        }
        List<IntermediateScope> intermediate = new ArrayList<>();
        Set<Long> typeIds = new LinkedHashSet<>();
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (ScmSupplierQualificationDtos.RuleScopeInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("资质规则适用范围不能为空");
            }
            if (input.qualificationTypeId() == null)
            {
                throw new ServiceException("资质类型ID不能为空");
            }
            String ownerType = requireOneOf(upperOrNull(input.ownerType()), OWNER_TYPES, "资质归属主体类型");
            String rawDimension = upperOrNull(input.categoryDimension());
            String categoryDimension = null;
            Long categoryId = input.categoryId();
            if (rawDimension == null)
            {
                if (categoryId != null)
                {
                    throw new ServiceException("分类维度不能为空");
                }
            }
            else
            {
                categoryDimension = requireOneOf(rawDimension, CATEGORY_DIMENSIONS, "分类维度");
                if (categoryId == null)
                {
                    throw new ServiceException("分类ID不能为空");
                }
                categoryIds.add(categoryId);
            }
            String businessScopeCode = upperOrNull(input.businessScopeCode());
            String riskLevel = upperOrNull(input.riskLevel());
            if (riskLevel != null)
            {
                requireOneOf(riskLevel, RISK_LEVELS, "风险等级");
            }
            int requiredFlag = requireFlag(input.requiredFlag(), "是否必需", 1);
            if (input.warningDays() != null && input.warningDays() < 0)
            {
                throw new ServiceException("预警天数不能小于0");
            }
            String rawExpiryAction = upperOrNull(input.expiryAction());
            if (rawExpiryAction != null)
            {
                requireOneOf(rawExpiryAction, EXPIRY_ACTIONS, "到期动作");
            }
            int isExclude = requireFlag(input.isExclude(), "是否排除", 0);
            typeIds.add(input.qualificationTypeId());
            intermediate.add(new IntermediateScope(input.qualificationTypeId(), ownerType, categoryDimension,
                    categoryId, businessScopeCode, input.materialCategoryId(), riskLevel, requiredFlag,
                    input.warningDays(), rawExpiryAction, isExclude));
        }
        Map<Long, ScmSupplierQualificationType> typeMap = loadTypes(typeIds);
        Map<Long, ScmSupplierCategory> categoryMap = categoryIds.isEmpty()
                ? Map.of() : loadCategories(categoryIds);
        List<NormalizedScope> normalized = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (IntermediateScope item : intermediate)
        {
            ScmSupplierQualificationType type = typeMap.get(item.qualificationTypeId);
            if (type == null)
            {
                throw new ServiceException("资质类型不存在：" + item.qualificationTypeId);
            }
            if (!TYPE_STATUS_ACTIVE.equals(type.getStatus()))
            {
                throw new ServiceException("资质类型已停用：" + item.qualificationTypeId);
            }
            if (!Objects.equals(item.ownerType, type.getOwnerType()))
            {
                throw new ServiceException("资质类型归属主体类型不匹配：" + item.qualificationTypeId);
            }
            if (item.categoryId != null)
            {
                ScmSupplierCategory category = categoryMap.get(item.categoryId);
                if (category == null)
                {
                    throw new ServiceException("供应商分类不存在：" + item.categoryId);
                }
                if (!CATEGORY_STATUS_ACTIVE.equals(category.getStatus()))
                {
                    throw new ServiceException("供应商分类已停用：" + item.categoryId);
                }
                if (!Objects.equals(item.categoryDimension, category.getCategoryDimension()))
                {
                    throw new ServiceException("分类维度不匹配：" + item.categoryId);
                }
            }
            int warningDays = item.warningDays != null ? item.warningDays
                    : (type.getDefaultWarningDays() == null ? 0 : type.getDefaultWarningDays());
            if (warningDays < 0)
            {
                throw new ServiceException("预警天数不能小于0");
            }
            String expiryAction = item.expiryAction != null ? item.expiryAction
                    : (type.getDefaultExpiryAction() == null ? EXPIRY_ACTION_WARNING_ONLY
                            : type.getDefaultExpiryAction());
            requireOneOf(expiryAction, EXPIRY_ACTIONS, "到期动作");
            String key = String.join("|",
                    item.categoryDimension == null ? "*" : item.categoryDimension,
                    item.categoryId == null ? "*" : String.valueOf(item.categoryId),
                    item.businessScopeCode == null ? "*" : item.businessScopeCode,
                    item.materialCategoryId == null ? "*" : String.valueOf(item.materialCategoryId),
                    item.riskLevel == null ? "*" : item.riskLevel,
                    String.valueOf(item.qualificationTypeId),
                    item.ownerType,
                    String.valueOf(item.requiredFlag),
                    String.valueOf(warningDays),
                    expiryAction,
                    String.valueOf(item.isExclude));
            if (!seen.add(key))
            {
                throw new ServiceException("资质规则适用范围不能重复");
            }
            normalized.add(new NormalizedScope(item.categoryDimension, item.categoryId, item.businessScopeCode,
                    item.materialCategoryId, item.riskLevel, item.qualificationTypeId, item.ownerType,
                    item.requiredFlag, warningDays, expiryAction, item.isExclude));
        }
        return normalized;
    }

    private Map<Long, ScmSupplierQualificationType> loadTypes(Set<Long> typeIds)
    {
        Map<Long, ScmSupplierQualificationType> map = new HashMap<>();
        if (typeIds.isEmpty())
        {
            return map;
        }
        List<ScmSupplierQualificationType> types = typeMapper.selectBatchIds(typeIds);
        if (types != null)
        {
            for (ScmSupplierQualificationType type : types)
            {
                if (type != null && type.getId() != null)
                {
                    map.put(type.getId(), type);
                }
            }
        }
        return map;
    }

    private Map<Long, ScmSupplierCategory> loadCategories(Set<Long> categoryIds)
    {
        Map<Long, ScmSupplierCategory> map = new HashMap<>();
        List<ScmSupplierCategory> categories = categoryMapper.selectBatchIds(categoryIds);
        if (categories != null)
        {
            for (ScmSupplierCategory category : categories)
            {
                if (category != null && category.getId() != null)
                {
                    map.put(category.getId(), category);
                }
            }
        }
        return map;
    }

    private List<ScmSupplierQualificationRuleScope> insertScopes(Long ruleId, List<NormalizedScope> scopes,
            LocalDateTime now)
    {
        List<ScmSupplierQualificationRuleScope> saved = new ArrayList<>();
        for (NormalizedScope scope : scopes)
        {
            ScmSupplierQualificationRuleScope entity = new ScmSupplierQualificationRuleScope();
            entity.setId(IdWorker.getId());
            entity.setRuleId(ruleId);
            entity.setCategoryDimension(scope.categoryDimension);
            entity.setCategoryId(scope.categoryId);
            entity.setBusinessScopeCode(scope.businessScopeCode);
            entity.setMaterialCategoryId(scope.materialCategoryId);
            entity.setRiskLevel(scope.riskLevel);
            entity.setQualificationTypeId(scope.qualificationTypeId);
            entity.setOwnerType(scope.ownerType);
            entity.setRequiredFlag(scope.requiredFlag);
            entity.setWarningDays(scope.warningDays);
            entity.setExpiryAction(scope.expiryAction);
            entity.setIsExclude(scope.isExclude);
            entity.setCreatedAt(now);
            scopeMapper.insert(entity);
            saved.add(entity);
        }
        return saved;
    }

    private RuleDetailVO detailOf(ScmSupplierQualificationRule rule,
            List<ScmSupplierQualificationRuleScope> scopes)
    {
        return new RuleDetailVO(RuleVO.from(rule), scopes.stream().map(RuleScopeVO::from).toList());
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

    private <T> List<T> nullToEmpty(List<T> list)
    {
        return list == null ? List.of() : list;
    }

    private record IntermediateScope(Long qualificationTypeId, String ownerType, String categoryDimension,
            Long categoryId, String businessScopeCode, Long materialCategoryId, String riskLevel,
            int requiredFlag, Integer warningDays, String expiryAction, int isExclude)
    {
    }

    private record NormalizedScope(String categoryDimension, Long categoryId, String businessScopeCode,
            Long materialCategoryId, String riskLevel, Long qualificationTypeId, String ownerType,
            int requiredFlag, int warningDays, String expiryAction, int isExclude)
    {
    }

    private record NormalizedRule(String ruleCode, String ruleName, LocalDateTime effectiveAt,
            LocalDateTime expireAt, int priority, String description, List<NormalizedScope> scopes)
    {
    }
}
