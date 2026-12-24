package com.bory.scm.supplier.performance.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import com.bory.common.utils.StringUtils;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.performance.constants.ScmSupplierPerformanceConstants;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAdjustment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceMetric;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRule;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRuleItem;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceSnapshot;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentQuery;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentReviewRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AssessmentCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AssessmentQuery;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.MetricInput;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleItemInput;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleQuery;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.SnapshotInput;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceAdjustmentMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceAssessmentMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceMetricMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceRuleItemMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceRuleMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceSnapshotMapper;
import com.bory.scm.supplier.performance.service.IScmSupplierPerformanceService;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AdjustmentVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AssessmentDetailVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AssessmentVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.MetricVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.RuleDetailVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.RuleItemVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.RuleVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.SnapshotVO;

@Service
public class ScmSupplierPerformanceServiceImpl implements IScmSupplierPerformanceService
{
    private final ScmSupplierPerformanceRuleMapper ruleMapper;
    private final ScmSupplierPerformanceRuleItemMapper ruleItemMapper;
    private final ScmSupplierPerformanceAssessmentMapper assessmentMapper;
    private final ScmSupplierPerformanceMetricMapper metricMapper;
    private final ScmSupplierPerformanceSnapshotMapper snapshotMapper;
    private final ScmSupplierPerformanceAdjustmentMapper adjustmentMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;

    public ScmSupplierPerformanceServiceImpl(ScmSupplierPerformanceRuleMapper ruleMapper,
            ScmSupplierPerformanceRuleItemMapper ruleItemMapper,
            ScmSupplierPerformanceAssessmentMapper assessmentMapper,
            ScmSupplierPerformanceMetricMapper metricMapper,
            ScmSupplierPerformanceSnapshotMapper snapshotMapper,
            ScmSupplierPerformanceAdjustmentMapper adjustmentMapper, ScmSupplierMapper supplierMapper,
            ScmNumberService numberService)
    {
        this.ruleMapper = ruleMapper;
        this.ruleItemMapper = ruleItemMapper;
        this.assessmentMapper = assessmentMapper;
        this.metricMapper = metricMapper;
        this.snapshotMapper = snapshotMapper;
        this.adjustmentMapper = adjustmentMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<RuleVO> pageRules(Page<ScmSupplierPerformanceRule> page, RuleQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPerformanceRule> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPerformanceRule::getRuleCode, keyword)
                        .or().like(ScmSupplierPerformanceRule::getRuleName, keyword));
            }
            String scope = ScmSupplierConstants.upperOrNull(query.getAssessmentScope());
            if (scope != null)
            {
                wrapper.eq(ScmSupplierPerformanceRule::getAssessmentScope,
                        ScmSupplierPerformanceConstants.requireOneOf(scope,
                                ScmSupplierPerformanceConstants.ASSESSMENT_SCOPES, "评价范围"));
            }
            String cycle = ScmSupplierConstants.upperOrNull(query.getAssessmentCycle());
            if (cycle != null)
            {
                wrapper.eq(ScmSupplierPerformanceRule::getAssessmentCycle,
                        ScmSupplierPerformanceConstants.requireOneOf(cycle,
                                ScmSupplierPerformanceConstants.ASSESSMENT_CYCLES, "评价周期"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getRuleStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierPerformanceRule::getRuleStatus,
                        ScmSupplierPerformanceConstants.requireOneOf(status,
                                ScmSupplierPerformanceConstants.RULE_STATUSES, "规则状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierPerformanceRule::getCreatedAt)
                .orderByDesc(ScmSupplierPerformanceRule::getId);
        return ruleMapper.selectPage(page, wrapper).convert(RuleVO::from);
    }

    @Override
    public RuleDetailVO ruleDetail(Long ruleId)
    {
        ScmSupplierPerformanceRule rule = ruleMapper.selectById(ruleId);
        if (rule == null)
        {
            throw new ServiceException("绩效规则不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPerformanceRuleItem> items = ruleItemMapper.selectByRuleId(ruleId);
        return ruleDetail(rule, items == null ? List.of() : items);
    }

    private RuleDetailVO ruleDetail(ScmSupplierPerformanceRule rule,
            List<ScmSupplierPerformanceRuleItem> items)
    {
        return new RuleDetailVO(RuleVO.from(rule), items.stream().map(RuleItemVO::from).toList());
    }

    @Override
    @Transactional
    public RuleDetailVO createRule(RuleCreateRequest request, Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("绩效规则请求不能为空");
        }
        String ruleCode = ScmSupplierConstants.upperOrNull(request.ruleCode());
        if (ruleCode == null)
        {
            throw new ServiceException("绩效规则编码不能为空");
        }
        String ruleName = ScmSupplierConstants.trimToNull(request.ruleName());
        if (ruleName == null)
        {
            throw new ServiceException("绩效规则名称不能为空");
        }
        String scope = ScmSupplierPerformanceConstants.requireOneOf(request.assessmentScope(),
                ScmSupplierPerformanceConstants.ASSESSMENT_SCOPES, "评价范围");
        String cycle = ScmSupplierPerformanceConstants.requireOneOf(request.assessmentCycle(),
                ScmSupplierPerformanceConstants.ASSESSMENT_CYCLES, "评价周期");
        BigDecimal minimumCompleteness = request.minimumCompleteness();
        if (minimumCompleteness == null || minimumCompleteness.compareTo(BigDecimal.ZERO) < 0
                || minimumCompleteness.compareTo(BigDecimal.ONE) > 0)
        {
            throw new ServiceException("最低完整度必须在0到1之间");
        }
        int allowPartial = ScmSupplierConstants.requireFlag(request.allowPartialAssessment(),
                "允许部分评价", ScmSupplierConstants.FLAG_NO);
        LocalDateTime effectiveAt = request.effectiveAt() == null ? LocalDateTime.now()
                : request.effectiveAt();
        if (request.expireAt() != null && !request.expireAt().isAfter(effectiveAt))
        {
            throw new ServiceException("规则失效时间必须晚于生效时间");
        }
        List<RuleItemInput> inputs = request.items();
        if (inputs == null || inputs.isEmpty())
        {
            throw new ServiceException("绩效评价指标不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        Long ruleId = IdWorker.getId();
        List<ScmSupplierPerformanceRuleItem> items = new ArrayList<>();
        BigDecimal weightSum = BigDecimal.ZERO;
        Set<String> metricKeys = new HashSet<>();
        int sort = 0;
        for (RuleItemInput input : inputs)
        {
            if (input == null)
            {
                throw new ServiceException("绩效评价指标不能为空");
            }
            sort++;
            String dimension = ScmSupplierPerformanceConstants.requireOneOf(input.dimensionCode(),
                    ScmSupplierPerformanceConstants.DIMENSIONS, "指标维度");
            String metricCode = ScmSupplierConstants.upperOrNull(input.metricCode());
            if (metricCode == null)
            {
                throw new ServiceException("指标编码不能为空");
            }
            String metricKey = dimension + "/" + metricCode;
            if (!metricKeys.add(metricCode))
            {
                throw new ServiceException("同一规则内指标不能重复：" + metricKey);
            }
            BigDecimal weight = input.metricWeight();
            if (weight == null || weight.compareTo(BigDecimal.ZERO) <= 0)
            {
                throw new ServiceException("指标权重必须大于0：" + metricCode);
            }
            weightSum = weightSum.add(weight);
            String scoringMethod = StringUtils.isBlank(input.scoringMethod()) ? "SCORE"
                    : ScmSupplierPerformanceConstants.requireOneOf(input.scoringMethod(),
                            ScmSupplierPerformanceConstants.SCORING_METHODS, "评分方式");
            String dataSource = StringUtils.isBlank(input.dataSource()) ? "SCM"
                    : ScmSupplierPerformanceConstants.requireOneOf(input.dataSource(),
                            ScmSupplierPerformanceConstants.DATA_SOURCES, "数据来源");
            String missingStrategy = StringUtils.isBlank(input.missingStrategy()) ? "REVIEW_REQUIRED"
                    : ScmSupplierPerformanceConstants.requireOneOf(input.missingStrategy(),
                            ScmSupplierPerformanceConstants.MISSING_STRATEGIES, "缺失数据处理策略");
            int enabled = ScmSupplierConstants.requireFlag(input.isEnabled(), "指标启用标记",
                    ScmSupplierConstants.FLAG_YES);
            ScmSupplierPerformanceRuleItem item = new ScmSupplierPerformanceRuleItem();
            item.setId(IdWorker.getId());
            item.setRuleId(ruleId);
            item.setDimensionCode(dimension);
            item.setMetricCode(metricCode);
            item.setMetricName(ScmSupplierConstants.trimToNull(input.metricName()) == null ? metricCode
                    : input.metricName().trim());
            item.setMetricWeight(weight);
            item.setScoringMethod(scoringMethod);
            item.setTargetValue(input.targetValue());
            item.setWarningThreshold(input.warningThreshold());
            item.setQualifiedThreshold(input.qualifiedThreshold());
            item.setExcellentThreshold(input.excellentThreshold());
            item.setDataSource(dataSource);
            item.setSourceMetricCode(ScmSupplierConstants.trimToNull(input.sourceMetricCode()));
            item.setMissingStrategy(missingStrategy);
            item.setIsEnabled(enabled);
            item.setSortOrder(input.sortOrder() == null ? sort : input.sortOrder());
            item.setCreatedAt(now);
            items.add(item);
        }
        if (weightSum.compareTo(BigDecimal.ONE) != 0)
        {
            throw new ServiceException("指标权重合计必须等于1");
        }
        ScmSupplierPerformanceRule rule = new ScmSupplierPerformanceRule();
        rule.setId(ruleId);
        rule.setRuleCode(ruleCode);
        rule.setRuleName(ruleName);
        rule.setVersionNo(ruleMapper.selectMaxVersionNo(ruleCode) + 1);
        rule.setAssessmentScope(scope);
        rule.setBusinessScopeCode(normalizeBusinessScope(request.businessScopeCode()));
        rule.setAssessmentCycle(cycle);
        rule.setMinimumCompleteness(minimumCompleteness);
        rule.setAllowPartialAssessment(allowPartial);
        rule.setEffectiveAt(effectiveAt);
        rule.setExpireAt(request.expireAt());
        rule.setRuleStatus(ScmSupplierPerformanceConstants.RULE_DRAFT);
        rule.setDescription(ScmSupplierConstants.trimToNull(request.description()));
        rule.setCreatedBy(operatorId);
        rule.setCreatedAt(now);
        try
        {
            ruleMapper.insert(rule);
            for (ScmSupplierPerformanceRuleItem item : items)
            {
                ruleItemMapper.insert(item);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("绩效规则版本或指标重复", HttpStatus.CONFLICT);
        }
        return ruleDetail(rule, items);
    }

    @Override
    @Transactional
    public RuleDetailVO activateRule(Long ruleId, Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        ScmSupplierPerformanceRule rule = ruleMapper.selectByIdForUpdate(ruleId);
        if (rule == null)
        {
            throw new ServiceException("绩效规则不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierPerformanceConstants.RULE_DRAFT.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅草稿状态的绩效规则允许启用");
        }
        List<ScmSupplierPerformanceRule> actives = ruleMapper.selectActiveByCodeForUpdate(rule.getRuleCode());
        if (actives != null)
        {
            for (ScmSupplierPerformanceRule active : actives)
            {
                if (active != null && !active.getId().equals(ruleId))
                {
                    active.setRuleStatus(ScmSupplierPerformanceConstants.RULE_SUPERSEDED);
                    ruleMapper.updateById(active);
                }
            }
        }
        rule.setRuleStatus(ScmSupplierPerformanceConstants.RULE_ACTIVE);
        ruleMapper.updateById(rule);
        List<ScmSupplierPerformanceRuleItem> items = ruleItemMapper.selectByRuleId(ruleId);
        return ruleDetail(rule, items == null ? List.of() : items);
    }

    @Override
    public IPage<AssessmentVO> pageAssessments(Page<ScmSupplierPerformanceAssessment> page,
            AssessmentQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPerformanceAssessment> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.and(w -> w.like(ScmSupplierPerformanceAssessment::getAssessmentCode, keyword));
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierPerformanceAssessment::getSupplierId, query.getSupplierId());
            }
            String scope = ScmSupplierConstants.upperOrNull(query.getAssessmentScope());
            if (scope != null)
            {
                wrapper.eq(ScmSupplierPerformanceAssessment::getAssessmentScope,
                        ScmSupplierPerformanceConstants.requireOneOf(scope,
                                ScmSupplierPerformanceConstants.ASSESSMENT_SCOPES, "评价范围"));
            }
            String cycle = ScmSupplierConstants.upperOrNull(query.getAssessmentCycle());
            if (cycle != null)
            {
                wrapper.eq(ScmSupplierPerformanceAssessment::getAssessmentCycle,
                        ScmSupplierPerformanceConstants.requireOneOf(cycle,
                                ScmSupplierPerformanceConstants.ASSESSMENT_CYCLES, "评价周期"));
            }
            String grade = ScmSupplierConstants.upperOrNull(query.getPerformanceGrade());
            if (grade != null)
            {
                wrapper.eq(ScmSupplierPerformanceAssessment::getPerformanceGrade, grade);
            }
            String status = ScmSupplierConstants.upperOrNull(query.getAssessmentStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierPerformanceAssessment::getAssessmentStatus,
                        ScmSupplierPerformanceConstants.requireOneOf(status,
                                ScmSupplierPerformanceConstants.ASSESSMENT_STATUSES, "评价状态"));
            }
        }
        wrapper.orderByDesc(ScmSupplierPerformanceAssessment::getCreatedAt)
                .orderByDesc(ScmSupplierPerformanceAssessment::getId);
        return assessmentMapper.selectPage(page, wrapper).convert(AssessmentVO::from);
    }

    @Override
    public AssessmentDetailVO assessmentDetail(Long assessmentId)
    {
        ScmSupplierPerformanceAssessment assessment = assessmentMapper.selectById(assessmentId);
        if (assessment == null)
        {
            throw new ServiceException("绩效评价不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierPerformanceMetric> metrics = metricMapper.selectByAssessmentId(assessmentId);
        List<ScmSupplierPerformanceSnapshot> snapshots = snapshotMapper.selectByAssessmentId(assessmentId);
        List<ScmSupplierPerformanceAdjustment> adjustments = adjustmentMapper.selectByAssessmentId(assessmentId);
        return new AssessmentDetailVO(AssessmentVO.from(assessment),
                metrics == null ? List.of() : metrics.stream().map(MetricVO::from).toList(),
                snapshots == null ? List.of() : snapshots.stream().map(SnapshotVO::from).toList(),
                adjustments == null ? List.of() : adjustments.stream().map(AdjustmentVO::from).toList());
    }

    @Override
    @Transactional
    public AssessmentDetailVO createAssessment(AssessmentCreateRequest request, Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("绩效评价请求不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || Integer.valueOf(1).equals(supplier.getDeleted()))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        if (request.periodStart() == null || request.periodEnd() == null
                || request.periodStart().isAfter(request.periodEnd()))
        {
            throw new ServiceException("评价周期起止日期不合法");
        }
        ScmSupplierPerformanceRule rule = ruleMapper.selectById(request.ruleId());
        if (rule == null)
        {
            throw new ServiceException("绩效规则不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierPerformanceConstants.RULE_ACTIVE.equals(rule.getRuleStatus()))
        {
            throw new ServiceException("仅启用状态的绩效规则允许用于评价");
        }
        String scope = StringUtils.isBlank(request.assessmentScope()) ? rule.getAssessmentScope()
                : ScmSupplierPerformanceConstants.requireOneOf(request.assessmentScope(),
                        ScmSupplierPerformanceConstants.ASSESSMENT_SCOPES, "评价范围");
        if (!scope.equals(rule.getAssessmentScope()))
        {
            throw new ServiceException("评价范围与绩效规则不一致");
        }
        String cycle = StringUtils.isBlank(request.assessmentCycle()) ? rule.getAssessmentCycle()
                : ScmSupplierPerformanceConstants.requireOneOf(request.assessmentCycle(),
                        ScmSupplierPerformanceConstants.ASSESSMENT_CYCLES, "评价周期");
        if (StringUtils.isNotBlank(rule.getAssessmentCycle()) && !cycle.equals(rule.getAssessmentCycle()))
        {
            throw new ServiceException("评价周期与绩效规则不一致");
        }
        String businessScope = normalizeBusinessScope(request.businessScopeCode());
        String ruleBusinessScope = normalizeBusinessScope(rule.getBusinessScopeCode());
        if (!"ALL".equals(ruleBusinessScope) && !ruleBusinessScope.equals(businessScope))
        {
            throw new ServiceException("评价业务范围与绩效规则不一致");
        }
        List<ScmSupplierPerformanceRuleItem> allItems = ruleItemMapper.selectByRuleId(rule.getId());
        List<ScmSupplierPerformanceRuleItem> items = allItems == null ? List.of() : allItems.stream()
                .filter(item -> item.getIsEnabled() != null && item.getIsEnabled() == 1).toList();
        if (items.isEmpty())
        {
            throw new ServiceException("绩效规则未配置启用的评价指标");
        }
        Map<String, MetricInput> inputMap = new LinkedHashMap<>();
        if (request.metrics() != null)
        {
            for (MetricInput input : request.metrics())
            {
                if (input == null)
                {
                    continue;
                }
                String code = ScmSupplierConstants.upperOrNull(input.metricCode());
                if (code == null)
                {
                    throw new ServiceException("绩效指标编码不能为空");
                }
                if (inputMap.put(code, input) != null)
                {
                    throw new ServiceException("绩效指标输入重复：" + code);
                }
            }
        }
        Set<String> enabledCodes = new HashSet<>();
        for (ScmSupplierPerformanceRuleItem item : items)
        {
            enabledCodes.add(item.getMetricCode());
        }
        for (String code : inputMap.keySet())
        {
            if (!enabledCodes.contains(code))
            {
                throw new ServiceException("绩效规则中不存在该评价指标：" + code);
            }
        }
        Long assessmentId = IdWorker.getId();
        LocalDateTime now = LocalDateTime.now();
        List<ScmSupplierPerformanceMetric> metricRows = new ArrayList<>();
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal includedWeight = BigDecimal.ZERO;
        BigDecimal weightedSum = BigDecimal.ZERO;
        Map<String, BigDecimal> dimensionWeight = new HashMap<>();
        Map<String, BigDecimal> dimensionWeighted = new HashMap<>();
        int includedCount = 0;
        int excludedCount = 0;
        boolean reviewRequired = false;
        for (ScmSupplierPerformanceRuleItem ruleItem : items)
        {
            String code = ruleItem.getMetricCode();
            MetricInput input = inputMap.get(code);
            BigDecimal actualValue = input == null ? null : input.actualValue();
            String dataStatus;
            if (input == null)
            {
                dataStatus = ScmSupplierPerformanceConstants.DATA_NO_DATA;
            }
            else if (StringUtils.isBlank(input.dataStatus()))
            {
                dataStatus = actualValue == null ? ScmSupplierPerformanceConstants.DATA_NO_DATA
                        : ScmSupplierPerformanceConstants.DATA_VALID;
            }
            else
            {
                dataStatus = ScmSupplierPerformanceConstants.requireOneOf(input.dataStatus(),
                        ScmSupplierPerformanceConstants.DATA_STATUSES, "指标数据状态");
            }
            boolean valid = ScmSupplierPerformanceConstants.DATA_VALID.equals(dataStatus)
                    || ScmSupplierPerformanceConstants.DATA_MANUAL.equals(dataStatus);
            if (valid && actualValue == null)
            {
                throw new ServiceException("有效指标缺少实际值：" + code);
            }
            BigDecimal weight = ruleItem.getMetricWeight();
            totalWeight = totalWeight.add(weight);
            BigDecimal metricScore = null;
            BigDecimal weightedScore = null;
            if (valid)
            {
                metricScore = calculateMetricScore(ruleItem, actualValue);
                weightedScore = metricScore.multiply(weight);
                includedWeight = includedWeight.add(weight);
                weightedSum = weightedSum.add(weightedScore);
                includedCount++;
                String dimension = ruleItem.getDimensionCode();
                dimensionWeight.merge(dimension, weight, BigDecimal::add);
                dimensionWeighted.merge(dimension, weightedScore, BigDecimal::add);
            }
            else
            {
                excludedCount++;
                if ("REVIEW_REQUIRED".equals(ruleItem.getMissingStrategy()))
                {
                    reviewRequired = true;
                }
            }
            ScmSupplierPerformanceMetric metric = new ScmSupplierPerformanceMetric();
            metric.setId(IdWorker.getId());
            metric.setAssessmentId(assessmentId);
            metric.setDimensionCode(ruleItem.getDimensionCode());
            metric.setMetricCode(code);
            metric.setMetricName(ruleItem.getMetricName());
            metric.setActualValue(actualValue);
            metric.setTargetValue(ruleItem.getTargetValue());
            metric.setMetricScore(metricScore);
            metric.setWeightSnapshot(weight);
            metric.setWeightedScore(weightedScore);
            metric.setDataStatus(dataStatus);
            metric.setSourceSystem(input != null && StringUtils.isNotBlank(input.sourceSystem())
                    ? input.sourceSystem().trim().toUpperCase() : ruleItem.getDataSource());
            metric.setSourceMetricCode(input != null && StringUtils.isNotBlank(input.sourceMetricCode())
                    ? input.sourceMetricCode().trim() : ruleItem.getSourceMetricCode());
            metric.setSourceReferenceId(input == null ? null
                    : ScmSupplierConstants.trimToNull(input.sourceReferenceId()));
            metric.setSourceVersion(input == null ? null
                    : ScmSupplierConstants.trimToNull(input.sourceVersion()));
            metric.setCalculationSnapshot(input == null ? null
                    : ScmSupplierConstants.trimToNull(input.calculationSnapshot()));
            metric.setCreatedAt(now);
            metricRows.add(metric);
        }
        BigDecimal completeness = totalWeight.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO
                : includedWeight.divide(totalWeight, 4, RoundingMode.HALF_UP);
        BigDecimal minCompleteness = rule.getMinimumCompleteness() == null ? new BigDecimal("0.8")
                : rule.getMinimumCompleteness();
        if (completeness.compareTo(minCompleteness) < 0)
        {
            throw new ServiceException("数据完整度低于绩效规则最低完整度要求");
        }
        if ((rule.getAllowPartialAssessment() == null || rule.getAllowPartialAssessment() != 1)
                && completeness.compareTo(BigDecimal.ONE) < 0)
        {
            throw new ServiceException("绩效规则不允许部分评价");
        }
        BigDecimal totalScore = includedWeight.compareTo(BigDecimal.ZERO) == 0 ? null
                : ScmSupplierPerformanceConstants.scale4(
                        weightedSum.divide(includedWeight, 8, RoundingMode.HALF_UP));
        String grade = ScmSupplierPerformanceConstants.gradeFromScore(totalScore);
        ScmSupplierPerformanceAssessment assessment = new ScmSupplierPerformanceAssessment();
        assessment.setId(assessmentId);
        assessment.setAssessmentCode(numberService.next(
                ScmSupplierPerformanceConstants.NUMBER_RULE_ASSESSMENT, assessmentId));
        assessment.setSupplierId(request.supplierId());
        assessment.setAssessmentScope(scope);
        assessment.setBusinessScopeCode(businessScope);
        assessment.setAssessmentCycle(cycle);
        assessment.setPeriodStart(request.periodStart());
        assessment.setPeriodEnd(request.periodEnd());
        assessment.setRuleId(rule.getId());
        assessment.setRuleVersionNo(rule.getVersionNo());
        assessment.setQualityScore(dimensionScore(dimensionWeight, dimensionWeighted, "QUALITY"));
        assessment.setDeliveryScore(dimensionScore(dimensionWeight, dimensionWeighted, "DELIVERY"));
        assessment.setCostScore(dimensionScore(dimensionWeight, dimensionWeighted, "COST"));
        assessment.setServiceScore(dimensionScore(dimensionWeight, dimensionWeighted, "SERVICE"));
        assessment.setCooperationScore(dimensionScore(dimensionWeight, dimensionWeighted, "COOPERATION"));
        assessment.setTotalScore(totalScore);
        assessment.setPerformanceGrade(grade);
        assessment.setDataCompleteness(completeness);
        assessment.setIncludedMetricCount(includedCount);
        assessment.setExcludedMetricCount(excludedCount);
        assessment.setPreviousAssessmentId(assessmentMapper.selectPreviousApproved(request.supplierId(),
                scope, businessScope, request.periodStart()));
        assessment.setAssessmentStatus(reviewRequired
                ? ScmSupplierPerformanceConstants.ASSESSMENT_REVIEW_REQUIRED
                : ScmSupplierPerformanceConstants.ASSESSMENT_COMPLETED);
        assessment.setAssessedAt(now);
        assessment.setIsVoided(0);
        assessment.setCreatedAt(now);
        List<ScmSupplierPerformanceSnapshot> snapshotRows = buildSnapshots(assessmentId, request.snapshots(),
                now);
        try
        {
            assessmentMapper.insert(assessment);
            for (ScmSupplierPerformanceMetric metric : metricRows)
            {
                metricMapper.insert(metric);
            }
            for (ScmSupplierPerformanceSnapshot snapshot : snapshotRows)
            {
                snapshotMapper.insert(snapshot);
            }
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("绩效评价编码或来源快照重复", HttpStatus.CONFLICT);
        }
        return new AssessmentDetailVO(AssessmentVO.from(assessment),
                metricRows.stream().map(MetricVO::from).toList(),
                snapshotRows.stream().map(SnapshotVO::from).toList(), List.of());
    }

    private List<ScmSupplierPerformanceSnapshot> buildSnapshots(Long assessmentId,
            List<SnapshotInput> inputs, LocalDateTime now)
    {
        if (inputs == null || inputs.isEmpty())
        {
            return List.of();
        }
        List<ScmSupplierPerformanceSnapshot> snapshots = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        String batchId = "PCB-" + assessmentId;
        for (SnapshotInput input : inputs)
        {
            if (input == null)
            {
                continue;
            }
            String metricCode = ScmSupplierConstants.upperOrNull(input.metricCode());
            String sourceSystem = ScmSupplierPerformanceConstants.requireOneOf(input.sourceSystem(),
                    ScmSupplierPerformanceConstants.DATA_SOURCES, "快照来源系统");
            String referenceType = ScmSupplierConstants.upperOrNull(input.sourceReferenceType());
            String referenceId = ScmSupplierConstants.trimToNull(input.sourceReferenceId());
            if (metricCode == null || referenceType == null || referenceId == null)
            {
                throw new ServiceException("来源快照的指标、引用类型和引用ID不能为空");
            }
            String version = ScmSupplierConstants.trimToNull(input.sourceVersion());
            String key = sourceSystem + "/" + referenceId + "/" + (version == null ? "" : version);
            if (!keys.add(key))
            {
                throw new ServiceException("绩效评价来源快照重复：" + sourceSystem + "/" + referenceId);
            }
            ScmSupplierPerformanceSnapshot snapshot = new ScmSupplierPerformanceSnapshot();
            snapshot.setId(IdWorker.getId());
            snapshot.setAssessmentId(assessmentId);
            snapshot.setCollectionBatchId(batchId);
            snapshot.setMetricCode(metricCode);
            snapshot.setSourceSystem(sourceSystem);
            snapshot.setSourceReferenceType(referenceType);
            snapshot.setSourceReferenceId(referenceId);
            snapshot.setSourceVersion(version);
            snapshot.setSourceEventId(ScmSupplierConstants.trimToNull(input.sourceEventId()));
            snapshot.setIncludedFlag(ScmSupplierConstants.requireFlag(input.includedFlag(), "快照纳入标记",
                    ScmSupplierConstants.FLAG_YES));
            snapshot.setExclusionReason(ScmSupplierConstants.trimToNull(input.exclusionReason()));
            snapshot.setRawValue(input.rawValue());
            snapshot.setNormalizedValue(input.normalizedValue());
            snapshot.setSnapshotData(ScmSupplierConstants.trimToNull(input.snapshotData()));
            snapshot.setCollectedAt(now);
            snapshots.add(snapshot);
        }
        return snapshots;
    }

    private BigDecimal dimensionScore(Map<String, BigDecimal> weights, Map<String, BigDecimal> weighted,
            String dimension)
    {
        BigDecimal weight = weights.get(dimension);
        if (weight == null || weight.compareTo(BigDecimal.ZERO) == 0)
        {
            return null;
        }
        return ScmSupplierPerformanceConstants.scale4(
                weighted.get(dimension).divide(weight, 8, RoundingMode.HALF_UP));
    }

    private BigDecimal calculateMetricScore(ScmSupplierPerformanceRuleItem item, BigDecimal actual)
    {
        String method = item.getScoringMethod() == null ? "SCORE" : item.getScoringMethod();
        switch (method)
        {
            case "SCORE":
                if (actual.compareTo(BigDecimal.ZERO) < 0 || actual.compareTo(new BigDecimal("100")) > 0)
                {
                    throw new ServiceException("指标得分必须在0到100之间：" + item.getMetricCode());
                }
                return actual;
            case "RATIO":
                if (actual.compareTo(BigDecimal.ZERO) < 0 || actual.compareTo(BigDecimal.ONE) > 0)
                {
                    throw new ServiceException("指标比率必须在0到1之间：" + item.getMetricCode());
                }
                return actual.multiply(new BigDecimal("100"));
            case "BOOLEAN":
                return actual.compareTo(BigDecimal.ZERO) > 0 ? new BigDecimal("100") : BigDecimal.ZERO;
            case "THRESHOLD":
                if (item.getExcellentThreshold() != null
                        && actual.compareTo(item.getExcellentThreshold()) >= 0)
                {
                    return new BigDecimal("100");
                }
                if (item.getQualifiedThreshold() != null
                        && actual.compareTo(item.getQualifiedThreshold()) >= 0)
                {
                    return new BigDecimal("85");
                }
                if (item.getWarningThreshold() != null
                        && actual.compareTo(item.getWarningThreshold()) >= 0)
                {
                    return new BigDecimal("60");
                }
                return new BigDecimal("40");
            default:
                throw new ServiceException("评分方式取值不合法：" + method);
        }
    }

    @Override
    @Transactional
    public AssessmentVO confirmAssessment(Long assessmentId, Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        ScmSupplierPerformanceAssessment assessment = assessmentMapper.selectByIdForUpdate(assessmentId);
        if (assessment == null)
        {
            throw new ServiceException("绩效评价不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierPerformanceConstants.CONFIRMABLE_ASSESSMENT_STATUSES.contains(
                assessment.getAssessmentStatus()))
        {
            throw new ServiceException("仅计算完成或待复核的绩效评价允许确认");
        }
        LocalDateTime now = LocalDateTime.now();
        assessment.setAssessmentStatus(ScmSupplierPerformanceConstants.ASSESSMENT_APPROVED);
        assessment.setReviewedBy(operatorId);
        assessment.setReviewedAt(now);
        assessment.setConfirmedAt(now);
        try
        {
            assessmentMapper.updateById(assessment);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("该供应商同范围周期已存在正式有效评价", HttpStatus.CONFLICT);
        }
        return AssessmentVO.from(assessment);
    }

    @Override
    @Transactional
    public AssessmentVO voidAssessment(Long assessmentId, Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        ScmSupplierPerformanceAssessment assessment = assessmentMapper.selectByIdForUpdate(assessmentId);
        if (assessment == null)
        {
            throw new ServiceException("绩效评价不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierPerformanceConstants.ASSESSMENT_VOIDED.equals(assessment.getAssessmentStatus()))
        {
            throw new ServiceException("绩效评价已作废");
        }
        assessment.setIsVoided(1);
        assessment.setAssessmentStatus(ScmSupplierPerformanceConstants.ASSESSMENT_VOIDED);
        assessment.setReviewedBy(operatorId);
        assessment.setReviewedAt(LocalDateTime.now());
        assessmentMapper.updateById(assessment);
        return AssessmentVO.from(assessment);
    }

    @Override
    public IPage<AdjustmentVO> pageAdjustments(Page<ScmSupplierPerformanceAdjustment> page,
            AdjustmentQuery query)
    {
        LambdaQueryWrapper<ScmSupplierPerformanceAdjustment> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            if (query.getAssessmentId() != null)
            {
                wrapper.eq(ScmSupplierPerformanceAdjustment::getAssessmentId, query.getAssessmentId());
            }
            String status = ScmSupplierConstants.upperOrNull(query.getAdjustmentStatus());
            if (status != null)
            {
                if (!Set.of(ScmSupplierPerformanceConstants.ADJUSTMENT_PENDING,
                        ScmSupplierPerformanceConstants.ADJUSTMENT_APPROVED,
                        ScmSupplierPerformanceConstants.ADJUSTMENT_REJECTED).contains(status))
                {
                    throw new ServiceException("绩效调整状态取值不合法：" + status);
                }
                wrapper.eq(ScmSupplierPerformanceAdjustment::getAdjustmentStatus, status);
            }
            String type = ScmSupplierConstants.upperOrNull(query.getAdjustmentType());
            if (type != null)
            {
                wrapper.eq(ScmSupplierPerformanceAdjustment::getAdjustmentType,
                        ScmSupplierPerformanceConstants.requireOneOf(type,
                                ScmSupplierPerformanceConstants.ADJUSTMENT_TYPES, "绩效调整类型"));
            }
        }
        wrapper.orderByDesc(ScmSupplierPerformanceAdjustment::getCreatedAt)
                .orderByDesc(ScmSupplierPerformanceAdjustment::getId);
        return adjustmentMapper.selectPage(page, wrapper).convert(AdjustmentVO::from);
    }

    @Override
    @Transactional
    public AdjustmentVO createAdjustment(AdjustmentCreateRequest request, Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("绩效调整请求不能为空");
        }
        String type = ScmSupplierPerformanceConstants.requireOneOf(request.adjustmentType(),
                ScmSupplierPerformanceConstants.ADJUSTMENT_TYPES, "绩效调整类型");
        String reason = ScmSupplierConstants.trimToNull(request.adjustmentReason());
        if (reason == null)
        {
            throw new ServiceException("绩效调整原因不能为空");
        }
        ScmSupplierPerformanceAssessment assessment = assessmentMapper.selectByIdForUpdate(
                request.assessmentId());
        if (assessment == null)
        {
            throw new ServiceException("绩效评价不存在", HttpStatus.NOT_FOUND);
        }
        if (ScmSupplierPerformanceConstants.ASSESSMENT_APPROVED.equals(assessment.getAssessmentStatus())
                || ScmSupplierPerformanceConstants.ASSESSMENT_VOIDED.equals(
                        assessment.getAssessmentStatus()))
        {
            throw new ServiceException("已确认或作废的绩效评价不能直接调整，请重新评价");
        }
        if (request.metricId() != null)
        {
            ScmSupplierPerformanceMetric metric = metricMapper.selectById(request.metricId());
            if (metric == null || !assessment.getId().equals(metric.getAssessmentId()))
            {
                throw new ServiceException("绩效指标不属于该评价");
            }
        }
        if ("METRIC_ADJUSTMENT".equals(type) && request.metricId() == null)
        {
            throw new ServiceException("指标调整必须指定绩效指标");
        }
        if (request.adjustedValue() == null)
        {
            throw new ServiceException("调整后值不能为空");
        }
        Long adjustmentId = IdWorker.getId();
        ScmSupplierPerformanceAdjustment adjustment = new ScmSupplierPerformanceAdjustment();
        adjustment.setId(adjustmentId);
        adjustment.setAdjustmentCode(numberService.next(
                ScmSupplierPerformanceConstants.NUMBER_RULE_ADJUSTMENT, adjustmentId));
        adjustment.setAssessmentId(assessment.getId());
        adjustment.setMetricId(request.metricId());
        adjustment.setAdjustmentType(type);
        adjustment.setOriginalValue(request.originalValue());
        adjustment.setAdjustedValue(request.adjustedValue());
        adjustment.setAdjustmentReason(reason);
        adjustment.setEvidenceFileId(request.evidenceFileId());
        adjustment.setAdjustmentStatus(ScmSupplierPerformanceConstants.ADJUSTMENT_PENDING);
        adjustment.setApplicantId(operatorId);
        adjustment.setCreatedAt(LocalDateTime.now());
        try
        {
            adjustmentMapper.insert(adjustment);
        }
        catch (DuplicateKeyException ex)
        {
            throw new ServiceException("绩效调整编码重复", HttpStatus.CONFLICT);
        }
        return AdjustmentVO.from(adjustment);
    }

    @Override
    @Transactional
    public AdjustmentVO reviewAdjustment(Long adjustmentId, AdjustmentReviewRequest request,
            Long operatorId)
    {
        ScmSupplierPerformanceConstants.requireOperator(operatorId);
        if (request == null)
        {
            throw new ServiceException("绩效调整审核请求不能为空");
        }
        String decision = ScmSupplierPerformanceConstants.requireOneOf(request.decision(),
                ScmSupplierPerformanceConstants.ADJUSTMENT_REVIEW_DECISIONS, "调整审核结果");
        ScmSupplierPerformanceAdjustment adjustment = adjustmentMapper.selectByIdForUpdate(adjustmentId);
        if (adjustment == null)
        {
            throw new ServiceException("绩效调整申请不存在", HttpStatus.NOT_FOUND);
        }
        if (!ScmSupplierPerformanceConstants.ADJUSTMENT_PENDING.equals(adjustment.getAdjustmentStatus()))
        {
            throw new ServiceException("仅待审核的绩效调整申请允许审核");
        }
        adjustment.setAdjustmentStatus(decision);
        adjustment.setReviewedBy(operatorId);
        adjustment.setReviewedAt(LocalDateTime.now());
        adjustmentMapper.updateById(adjustment);
        return AdjustmentVO.from(adjustment);
    }

    private static String normalizeBusinessScope(String value)
    {
        String normalized = ScmSupplierConstants.upperOrNull(value);
        return normalized == null ? "ALL" : normalized;
    }
}
