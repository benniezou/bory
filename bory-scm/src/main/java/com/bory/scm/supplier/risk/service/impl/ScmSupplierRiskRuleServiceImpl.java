package com.bory.scm.supplier.risk.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRuleItem;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.HardTriggerCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleItemInput;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.RuleQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.TriggerQuery;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskHardTriggerRuleMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskRuleItemMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskRuleMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierRiskRuleService;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.HardTriggerRuleVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RuleDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RuleItemVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.RuleVO;

@Service
public class ScmSupplierRiskRuleServiceImpl implements IScmSupplierRiskRuleService
{
    private static final BigDecimal DEFAULT_LOW_MAX = new BigDecimal("24");
    private static final BigDecimal DEFAULT_MEDIUM_MAX = new BigDecimal("49");
    private static final BigDecimal DEFAULT_HIGH_MAX = new BigDecimal("74");
    private static final BigDecimal DEFAULT_CRITICAL_MIN = new BigDecimal("75");

    private final ScmSupplierRiskRuleMapper ruleMapper;
    private final ScmSupplierRiskRuleItemMapper itemMapper;
    private final ScmSupplierRiskHardTriggerRuleMapper triggerMapper;

    public ScmSupplierRiskRuleServiceImpl(ScmSupplierRiskRuleMapper ruleMapper,
            ScmSupplierRiskRuleItemMapper itemMapper, ScmSupplierRiskHardTriggerRuleMapper triggerMapper)
    {
        this.ruleMapper = ruleMapper;
        this.itemMapper = itemMapper;
        this.triggerMapper = triggerMapper;
    }

    @Override
    public IPage<RuleVO> pageRules(Page<ScmSupplierRiskRule> page, RuleQuery query)
    {
        LambdaQueryWrapper<ScmSupplierRiskRule> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierRiskRule::getRuleCode, keyword)
                        .or().like(ScmSupplierRiskRule::getRuleName, keyword));
            }
            String scope = ScmSupplierConstants.upperOrNull(query.getAssessmentScope());
            if (scope != null)
            {
                wrapper.eq(ScmSupplierRiskRule::getAssessmentScope,
                        ScmSupplierConstants.requireOneOf(scope,
                                ScmSupplierRiskConstants.ASSESSMENT_SCOPES, "评估范围"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getRuleStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierRiskRule::getRuleStatus,
                        ScmSupplierConstants.requireOneOf(status,
                                ScmSupplierRiskConstants.RULE_STATUSES, "规则状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierRiskRule::getCreatedAt).orderByDesc(ScmSupplierRiskRule::getId);
        return ruleMapper.selectPage(page, wrapper).convert(RuleVO::from);
    }

    @Override
    public RuleDetailVO ruleDetail(Long ruleId)
    {
        ScmSupplierRiskRule rule = ruleMapper.selectById(ruleId);
        if (rule == null)
        {
            throw new ServiceException("风险规则不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierRiskRuleItem> items = itemMapper.selectByRuleId(ruleId);
        return new RuleDetailVO(RuleVO.from(rule),
                items == null ? List.of() : items.stream().map(RuleItemVO::from).toList());
    }

    @Override
    @Transactional
    public RuleDetailVO createRule(RuleCreateRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("风险规则请求不能为空");
        }
        String ruleCode = ScmSupplierConstants.upperOrNull(request.ruleCode());
        if (ruleCode == null)
        {
            throw new ServiceException("规则编码不能为空");
        }
        String ruleName = ScmSupplierConstants.trimToNull(request.ruleName());
        if (ruleName == null)
        {
            throw new ServiceException("规则名称不能为空");
        }
        String scope = ScmSupplierConstants.requireOneOf(
                ScmSupplierConstants.upperOrNull(request.assessmentScope()),
                ScmSupplierRiskConstants.ASSESSMENT_SCOPES, "评估范围");
        BigDecimal lowMax = request.lowMaxScore() == null ? DEFAULT_LOW_MAX : request.lowMaxScore();
        BigDecimal mediumMax = request.mediumMaxScore() == null ? DEFAULT_MEDIUM_MAX : request.mediumMaxScore();
        BigDecimal highMax = request.highMaxScore() == null ? DEFAULT_HIGH_MAX : request.highMaxScore();
        BigDecimal criticalMin = request.criticalMinScore() == null ? DEFAULT_CRITICAL_MIN
                : request.criticalMinScore();
        validateThresholds(lowMax, mediumMax, highMax, criticalMin);

        List<ScmSupplierRiskRuleItem> items = buildRuleItems(request.items(), null);
        BigDecimal weightSum = BigDecimal.ZERO;
        for (ScmSupplierRiskRuleItem item : items)
        {
            weightSum = weightSum.add(item.getWeight());
        }
        if (weightSum.compareTo(BigDecimal.ONE) != 0)
        {
            throw new ServiceException("指标权重合计必须等于1");
        }
        Set<String> metricKeys = new HashSet<>();
        for (ScmSupplierRiskRuleItem item : items)
        {
            String key = item.getDimensionCode() + "/" + item.getMetricCode();
            if (!metricKeys.add(key))
            {
                throw new ServiceException("同一规则内指标不能重复：" + key);
            }
        }

        Integer maxVersion = ruleMapper.selectMaxVersionNo(ruleCode);
        int nextVersion = (maxVersion == null ? 0 : maxVersion) + 1;
        ScmSupplierRiskRule rule = new ScmSupplierRiskRule();
        rule.setId(IdWorker.getId());
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        rule.setVersionNo(nextVersion);
        rule.setAssessmentScope(scope);
        rule.setEffectiveAt(request.effectiveAt() == null ? LocalDateTime.now() : request.effectiveAt());
        rule.setExpireAt(request.expireAt());
        rule.setLowMaxScore(lowMax);
        rule.setMediumMaxScore(mediumMax);
        rule.setHighMaxScore(highMax);
        rule.setCriticalMinScore(criticalMin);
        rule.setRuleStatus("DRAFT");
        rule.setCreatedAt(LocalDateTime.now());
        try
        {
            ruleMapper.insert(rule);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("风险规则版本已存在，请重试", HttpStatus.CONFLICT);
        }
        List<RuleItemVO> itemVOs = new ArrayList<>();
        for (ScmSupplierRiskRuleItem item : items)
        {
            item.setRuleId(rule.getId());
            itemMapper.insert(item);
            itemVOs.add(RuleItemVO.from(item));
        }
        return new RuleDetailVO(RuleVO.from(rule), itemVOs);
    }

    @Override
    @Transactional
    public RuleDetailVO activateRule(Long ruleId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierRiskRule draft = ruleMapper.selectByIdForUpdate(ruleId);
        if (draft == null)
        {
            throw new ServiceException("风险规则不存在", HttpStatus.NOT_FOUND);
        }
        if (!"DRAFT".equals(draft.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的风险规则允许启用");
        }
        List<ScmSupplierRiskRule> actives = ruleMapper.selectActiveByCodeForUpdate(draft.getRuleCode());
        if (actives != null)
        {
            for (ScmSupplierRiskRule active : actives)
            {
                if (!active.getId().equals(draft.getId()))
                {
                    active.setRuleStatus("SUPERSEDED");
                    ruleMapper.updateById(active);
                }
            }
        }
        draft.setRuleStatus("ACTIVE");
        ruleMapper.updateById(draft);
        List<ScmSupplierRiskRuleItem> items = itemMapper.selectByRuleId(ruleId);
        return new RuleDetailVO(RuleVO.from(draft),
                items == null ? List.of() : items.stream().map(RuleItemVO::from).toList());
    }

    @Override
    public IPage<HardTriggerRuleVO> pageHardTriggers(Page<ScmSupplierRiskHardTriggerRule> page,
            TriggerQuery query)
    {
        LambdaQueryWrapper<ScmSupplierRiskHardTriggerRule> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierRiskHardTriggerRule::getTriggerCode, keyword)
                        .or().like(ScmSupplierRiskHardTriggerRule::getTriggerName, keyword));
            }
            String targetType = ScmSupplierConstants.upperOrNull(query.getTargetType());
            if (targetType != null)
            {
                wrapper.eq(ScmSupplierRiskHardTriggerRule::getTargetType, targetType);
            }
            String eventType = ScmSupplierConstants.upperOrNull(query.getEventType());
            if (eventType != null)
            {
                wrapper.eq(ScmSupplierRiskHardTriggerRule::getEventType, eventType);
            }
            String status = ScmSupplierConstants.upperOrNull(query.getRuleStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierRiskHardTriggerRule::getRuleStatus,
                        ScmSupplierConstants.requireOneOf(status,
                                ScmSupplierRiskConstants.RULE_STATUSES, "规则状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierRiskHardTriggerRule::getCreatedAt)
                .orderByDesc(ScmSupplierRiskHardTriggerRule::getId);
        return triggerMapper.selectPage(page, wrapper).convert(HardTriggerRuleVO::from);
    }

    @Override
    @Transactional
    public HardTriggerRuleVO createHardTrigger(HardTriggerCreateRequest request, Long operatorId)
    {
        requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("硬触发规则请求不能为空");
        }
        String triggerCode = ScmSupplierConstants.upperOrNull(request.triggerCode());
        if (triggerCode == null)
        {
            throw new ServiceException("触发编码不能为空");
        }
        String triggerName = ScmSupplierConstants.trimToNull(request.triggerName());
        if (triggerName == null)
        {
            throw new ServiceException("触发名称不能为空");
        }
        String targetType = ScmSupplierConstants.upperOrNull(request.targetType());
        if (targetType == null || (!"ANY".equals(targetType)
                && !ScmSupplierRiskConstants.EVENT_TARGET_TYPES.contains(targetType)))
        {
            throw new ServiceException("目标类型取值不合法：" + targetType);
        }
        String eventType = ScmSupplierConstants.upperOrNull(request.eventType());
        if (eventType == null)
        {
            throw new ServiceException("事件类型不能为空");
        }
        ScmSupplierRiskSnapshots.validateJsonObject(request.triggerCondition(), "触发条件");
        String triggeredLevel = ScmSupplierRiskConstants.requireRiskLevel(request.triggeredLevel(), "触发等级");
        String actionCode = ScmSupplierRiskConstants.requireActionCode(request.actionCode());
        int emergencyFlag = ScmSupplierConstants.requireFlag(request.emergencyFlag(), "紧急标记",
                ScmSupplierRiskConstants.FLAG_NO);
        int approvalRequired = ScmSupplierConstants.requireFlag(request.approvalRequired(), "审批标记",
                ScmSupplierRiskConstants.FLAG_YES);

        Integer maxVersion = triggerMapper.selectMaxVersionNo(triggerCode);
        int nextVersion = (maxVersion == null ? 0 : maxVersion) + 1;
        ScmSupplierRiskHardTriggerRule rule = new ScmSupplierRiskHardTriggerRule();
        rule.setId(IdWorker.getId());
        rule.setTriggerCode(triggerCode);
        rule.setTriggerName(triggerName);
        rule.setTargetType(targetType);
        rule.setEventType(eventType);
        rule.setTriggerCondition(request.triggerCondition());
        rule.setTriggeredLevel(triggeredLevel);
        rule.setActionCode(actionCode);
        rule.setEmergencyFlag(emergencyFlag);
        rule.setApprovalRequired(approvalRequired);
        rule.setRuleStatus("DRAFT");
        rule.setVersionNo(nextVersion);
        rule.setCreatedAt(LocalDateTime.now());
        try
        {
            triggerMapper.insert(rule);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("硬触发规则版本已存在，请重试", HttpStatus.CONFLICT);
        }
        return HardTriggerRuleVO.from(rule);
    }

    @Override
    @Transactional
    public HardTriggerRuleVO activateHardTrigger(Long triggerId, Long operatorId)
    {
        requireOperator(operatorId);
        ScmSupplierRiskHardTriggerRule draft = triggerMapper.selectByIdForUpdate(triggerId);
        if (draft == null)
        {
            throw new ServiceException("硬触发规则不存在", HttpStatus.NOT_FOUND);
        }
        if (!"DRAFT".equals(draft.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的硬触发规则允许启用");
        }
        List<ScmSupplierRiskHardTriggerRule> actives = triggerMapper
                .selectActiveByCodeForUpdate(draft.getTriggerCode());
        if (actives != null)
        {
            for (ScmSupplierRiskHardTriggerRule active : actives)
            {
                if (!active.getId().equals(draft.getId()))
                {
                    active.setRuleStatus("SUPERSEDED");
                    triggerMapper.updateById(active);
                }
            }
        }
        draft.setRuleStatus("ACTIVE");
        triggerMapper.updateById(draft);
        return HardTriggerRuleVO.from(draft);
    }

    private static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    private static void validateThresholds(BigDecimal lowMax, BigDecimal mediumMax, BigDecimal highMax,
            BigDecimal criticalMin)
    {
        if (lowMax.compareTo(BigDecimal.ZERO) < 0
                || lowMax.compareTo(mediumMax) >= 0
                || mediumMax.compareTo(highMax) >= 0
                || highMax.compareTo(criticalMin) >= 0
                || criticalMin.compareTo(new BigDecimal("100")) > 0)
        {
            throw new ServiceException("评分区间配置不合法");
        }
    }

    private static List<ScmSupplierRiskRuleItem> buildRuleItems(List<RuleItemInput> inputs, Long ruleId)
    {
        List<ScmSupplierRiskRuleItem> items = new ArrayList<>();
        if (inputs == null)
        {
            return items;
        }
        int index = 0;
        for (RuleItemInput input : inputs)
        {
            index++;
            if (input == null)
            {
                throw new ServiceException("风险规则指标不能为空");
            }
            String dimension = ScmSupplierConstants.upperOrNull(input.dimensionCode());
            String metric = ScmSupplierConstants.upperOrNull(input.metricCode());
            if (dimension == null)
            {
                throw new ServiceException("指标维度不能为空");
            }
            if (metric == null)
            {
                throw new ServiceException("指标编码不能为空");
            }
            String metricName = ScmSupplierConstants.trimToNull(input.metricName());
            if (metricName == null)
            {
                throw new ServiceException("指标名称不能为空");
            }
            if (input.weight() == null || input.weight().compareTo(BigDecimal.ZERO) <= 0
                    || input.weight().compareTo(BigDecimal.ONE) > 0)
            {
                throw new ServiceException("指标权重必须大于0且不超过1");
            }
            String scoringMethod = ScmSupplierConstants.upperOrNull(input.scoringMethod());
            if (scoringMethod == null)
            {
                scoringMethod = "SCORE";
            }
            scoringMethod = ScmSupplierConstants.requireOneOf(scoringMethod,
                    ScmSupplierRiskConstants.SCORING_METHODS, "评分方法");
            if (ScmSupplierConstants.trimToNull(input.thresholdConfig()) != null)
            {
                ScmSupplierRiskSnapshots.validateJsonObject(input.thresholdConfig(), "评分阈值配置");
            }
            String dataSource = ScmSupplierConstants.upperOrNull(input.dataSource());
            if (dataSource == null)
            {
                dataSource = "SCM";
            }
            dataSource = ScmSupplierConstants.requireOneOf(dataSource,
                    ScmSupplierRiskConstants.DATA_SOURCES, "数据来源");
            String missingStrategy = ScmSupplierConstants.upperOrNull(input.missingStrategy());
            if (missingStrategy == null)
            {
                missingStrategy = "REVIEW_REQUIRED";
            }
            missingStrategy = ScmSupplierConstants.requireOneOf(missingStrategy,
                    ScmSupplierRiskConstants.MISSING_STRATEGIES, "缺失数据处理策略");
            int isEnabled = ScmSupplierConstants.requireFlag(input.isEnabled(), "启用标记",
                    ScmSupplierRiskConstants.FLAG_YES);
            ScmSupplierRiskRuleItem item = new ScmSupplierRiskRuleItem();
            item.setId(IdWorker.getId());
            item.setRuleId(ruleId);
            item.setDimensionCode(dimension);
            item.setMetricCode(metric);
            item.setMetricName(metricName);
            item.setWeight(input.weight());
            item.setScoringMethod(scoringMethod);
            item.setThresholdConfig(ScmSupplierConstants.trimToNull(input.thresholdConfig()));
            item.setDataSource(dataSource);
            item.setSourceMetricCode(ScmSupplierConstants.trimToNull(input.sourceMetricCode()));
            item.setMissingStrategy(missingStrategy);
            item.setIsEnabled(isEnabled);
            item.setSortOrder(input.sortOrder() == null ? index : input.sortOrder());
            items.add(item);
        }
        return items;
    }
}
