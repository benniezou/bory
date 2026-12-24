package com.bory.scm.supplier.risk.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport.Snapshot;
import com.bory.scm.supplier.risk.constants.ScmSupplierRiskConstants;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessment;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskAssessmentItem;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEvent;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskEventAssessmentRel;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskHardTriggerRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRule;
import com.bory.scm.supplier.risk.domain.ScmSupplierRiskRuleItem;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspension;
import com.bory.scm.supplier.risk.domain.ScmSupplierSuspensionHistory;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.AssessmentCreateRequest;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.AssessmentQuery;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.EventLinkInput;
import com.bory.scm.supplier.risk.dto.ScmSupplierRiskDtos.MetricInput;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskAssessmentItemMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskAssessmentMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventAssessmentRelMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskHardTriggerRuleMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskRuleItemMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskRuleMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionHistoryMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierSuspensionMapper;
import com.bory.scm.supplier.risk.service.IScmSupplierRiskAssessmentService;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.AssessmentSnapshot;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.AssessmentSnapshotItem;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.HardTriggerSnapshot;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.RuleThresholdSnapshot;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentDetailVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentEventRelVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentItemVO;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentVO;

@Service
public class ScmSupplierRiskAssessmentServiceImpl implements IScmSupplierRiskAssessmentService
{
    private final ScmSupplierRiskAssessmentMapper assessmentMapper;
    private final ScmSupplierRiskAssessmentItemMapper itemMapper;
    private final ScmSupplierRiskEventAssessmentRelMapper relMapper;
    private final ScmSupplierRiskEventMapper eventMapper;
    private final ScmSupplierRiskRuleMapper ruleMapper;
    private final ScmSupplierRiskRuleItemMapper ruleItemMapper;
    private final ScmSupplierRiskHardTriggerRuleMapper triggerMapper;
    private final ScmSupplierSuspensionMapper suspensionMapper;
    private final ScmSupplierSuspensionHistoryMapper historyMapper;
    private final ScmSupplierMapper supplierMapper;
    private final ScmNumberService numberService;

    public ScmSupplierRiskAssessmentServiceImpl(ScmSupplierRiskAssessmentMapper assessmentMapper,
            ScmSupplierRiskAssessmentItemMapper itemMapper, ScmSupplierRiskEventAssessmentRelMapper relMapper,
            ScmSupplierRiskEventMapper eventMapper, ScmSupplierRiskRuleMapper ruleMapper,
            ScmSupplierRiskRuleItemMapper ruleItemMapper, ScmSupplierRiskHardTriggerRuleMapper triggerMapper,
            ScmSupplierSuspensionMapper suspensionMapper, ScmSupplierSuspensionHistoryMapper historyMapper,
            ScmSupplierMapper supplierMapper, ScmNumberService numberService)
    {
        this.assessmentMapper = assessmentMapper;
        this.itemMapper = itemMapper;
        this.relMapper = relMapper;
        this.eventMapper = eventMapper;
        this.ruleMapper = ruleMapper;
        this.ruleItemMapper = ruleItemMapper;
        this.triggerMapper = triggerMapper;
        this.suspensionMapper = suspensionMapper;
        this.historyMapper = historyMapper;
        this.supplierMapper = supplierMapper;
        this.numberService = numberService;
    }

    @Override
    public IPage<AssessmentVO> pageAssessments(Page<ScmSupplierRiskAssessment> page, AssessmentQuery query)
    {
        LambdaQueryWrapper<ScmSupplierRiskAssessment> wrapper = new LambdaQueryWrapper<>();
        if (query != null)
        {
            String keyword = ScmSupplierConstants.trimToNull(query.getKeyword());
            if (keyword != null)
            {
                wrapper.like(ScmSupplierRiskAssessment::getAssessmentCode, keyword);
            }
            if (query.getSupplierId() != null)
            {
                wrapper.eq(ScmSupplierRiskAssessment::getSupplierId, query.getSupplierId());
            }
            String targetType = ScmSupplierConstants.upperOrNull(query.getTargetType());
            if (targetType != null)
            {
                wrapper.eq(ScmSupplierRiskAssessment::getTargetType,
                        ScmSupplierConstants.requireOneOf(targetType,
                                ScmSupplierRiskConstants.RISK_TARGET_TYPES, "评估目标类型"));
            }
            if (query.getTargetId() != null)
            {
                wrapper.eq(ScmSupplierRiskAssessment::getTargetId, query.getTargetId());
            }
            String riskLevel = ScmSupplierConstants.upperOrNull(query.getRiskLevel());
            if (riskLevel != null)
            {
                wrapper.eq(ScmSupplierRiskAssessment::getRiskLevel,
                        ScmSupplierRiskConstants.requireRiskLevel(riskLevel, "风险等级"));
            }
            String status = ScmSupplierConstants.upperOrNull(query.getAssessmentStatus());
            if (status != null)
            {
                wrapper.eq(ScmSupplierRiskAssessment::getAssessmentStatus,
                        ScmSupplierRiskConstants.requireAssessmentStatus(status));
            }
        }
        wrapper.orderByDesc(ScmSupplierRiskAssessment::getAssessedAt)
                .orderByDesc(ScmSupplierRiskAssessment::getId);
        return assessmentMapper.selectPage(page, wrapper).convert(AssessmentVO::from);
    }

    @Override
    public AssessmentDetailVO assessmentDetail(Long assessmentId)
    {
        ScmSupplierRiskAssessment assessment = assessmentMapper.selectById(assessmentId);
        if (assessment == null)
        {
            throw new ServiceException("风险评估不存在", HttpStatus.NOT_FOUND);
        }
        List<ScmSupplierRiskAssessmentItem> items = itemMapper.selectByAssessmentId(assessmentId);
        List<ScmSupplierRiskEventAssessmentRel> rels = relMapper.selectByAssessmentId(assessmentId);
        return detailOf(assessment, items, rels);
    }

    @Override
    @Transactional
    public AssessmentDetailVO createAssessment(AssessmentCreateRequest request, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        if (request == null)
        {
            throw new ServiceException("风险评估请求不能为空");
        }
        if (request.supplierId() == null)
        {
            throw new ServiceException("供应商ID不能为空");
        }
        ScmSupplier supplier = supplierMapper.selectById(request.supplierId());
        if (supplier == null || (supplier.getDeleted() != null && supplier.getDeleted() != 0))
        {
            throw new ServiceException("供应商不存在", HttpStatus.NOT_FOUND);
        }
        String targetType = ScmSupplierConstants.requireOneOf(
                ScmSupplierConstants.upperOrNull(request.targetType()),
                ScmSupplierRiskConstants.RISK_TARGET_TYPES, "评估目标类型");
        Long targetId = request.targetId();
        if (targetId == null)
        {
            if ("SUPPLIER".equals(targetType))
            {
                targetId = request.supplierId();
            }
            else
            {
                throw new ServiceException("评估目标ID不能为空");
            }
        }
        String assessmentType = ScmSupplierRiskConstants.requireAssessmentType(request.assessmentType());
        ScmSupplierRiskRule rule = resolveRule(request.ruleId(), targetType);
        List<ScmSupplierRiskRuleItem> ruleItems = ruleItemMapper.selectByRuleId(rule.getId());
        if (ruleItems == null)
        {
            ruleItems = List.of();
        }
        List<ScmSupplierRiskRuleItem> enabledItems = ruleItems.stream()
                .filter(item -> item.getIsEnabled() == null || item.getIsEnabled() == 1)
                .toList();
        if (enabledItems.isEmpty())
        {
            throw new ServiceException("风险评估规则未配置有效指标");
        }
        Map<String, MetricInput> metricMap = new LinkedHashMap<>();
        if (request.metrics() != null)
        {
            for (MetricInput metric : request.metrics())
            {
                if (metric == null)
                {
                    continue;
                }
                String code = ScmSupplierConstants.upperOrNull(metric.metricCode());
                if (code != null)
                {
                    metricMap.put(code, metric);
                }
            }
        }

        LocalDateTime now = LocalDateTime.now();
        BigDecimal totalWeight = BigDecimal.ZERO;
        BigDecimal scoredWeight = BigDecimal.ZERO;
        BigDecimal scoreSum = BigDecimal.ZERO;
        List<String> missingMetricCodes = new ArrayList<>();
        List<AssessmentSnapshotItem> snapshotItems = new ArrayList<>();
        List<ScmSupplierRiskAssessmentItem> entityItems = new ArrayList<>();

        for (ScmSupplierRiskRuleItem ruleItem : enabledItems)
        {
            BigDecimal weight = ruleItem.getWeight() == null ? BigDecimal.ZERO : ruleItem.getWeight();
            totalWeight = totalWeight.add(weight);
            String scoringMethod = ScmSupplierConstants.upperOrNull(ruleItem.getScoringMethod());
            if (scoringMethod == null)
            {
                scoringMethod = "SCORE";
            }
            MetricInput metric = metricMap.get(ruleItem.getMetricCode());
            String dataStatus;
            BigDecimal actualValue = null;
            BigDecimal targetValue = null;
            BigDecimal metricScore = null;
            BigDecimal weightedScore = null;
            String sourceSystem = ruleItem.getDataSource();
            String sourceReferenceId = null;
            String sourceVersion = null;
            String metricSnapshotRaw = null;
            Map<String, Object> metricSnapshotMap = null;

            if (metric == null || metric.actualValue() == null)
            {
                dataStatus = "NO_DATA";
            }
            else
            {
                actualValue = metric.actualValue();
                targetValue = metric.targetValue();
                dataStatus = ScmSupplierConstants.upperOrNull(metric.dataStatus());
                if (dataStatus == null)
                {
                    dataStatus = "VALID";
                }
                ScmSupplierConstants.requireOneOf(dataStatus,
                        ScmSupplierRiskConstants.METRIC_DATA_STATUSES, "指标数据状态");
                String inputSource = ScmSupplierConstants.upperOrNull(metric.sourceSystem());
                if (inputSource != null)
                {
                    sourceSystem = inputSource;
                }
                sourceReferenceId = ScmSupplierConstants.trimToNull(metric.sourceReferenceId());
                sourceVersion = ScmSupplierConstants.trimToNull(metric.sourceVersion());
                metricSnapshotRaw = ScmSupplierConstants.trimToNull(metric.metricSnapshot());
                metricSnapshotMap = ScmSupplierRiskSnapshots.parseMapOrNull(metricSnapshotRaw, "指标快照");
                if ("VALID".equals(dataStatus))
                {
                    metricScore = calculateMetricScore(scoringMethod, actualValue, targetValue);
                    if (metricScore != null)
                    {
                        metricScore = metricScore.setScale(4, RoundingMode.HALF_UP);
                        weightedScore = metricScore.multiply(weight).setScale(4, RoundingMode.HALF_UP);
                    }
                }
            }
            if (metricScore == null)
            {
                missingMetricCodes.add(ruleItem.getMetricCode());
            }
            else
            {
                scoredWeight = scoredWeight.add(weight);
                scoreSum = scoreSum.add(weightedScore);
            }
            if (metric != null && actualValue == null)
            {
                String inputSource = ScmSupplierConstants.upperOrNull(metric.sourceSystem());
                if (inputSource != null)
                {
                    sourceSystem = inputSource;
                }
                sourceReferenceId = ScmSupplierConstants.trimToNull(metric.sourceReferenceId());
                sourceVersion = ScmSupplierConstants.trimToNull(metric.sourceVersion());
            }

            ScmSupplierRiskAssessmentItem item = new ScmSupplierRiskAssessmentItem();
            item.setId(IdWorker.getId());
            item.setDimensionCode(ruleItem.getDimensionCode());
            item.setMetricCode(ruleItem.getMetricCode());
            item.setMetricName(ruleItem.getMetricName());
            item.setActualValue(actualValue);
            item.setTargetValue(targetValue);
            item.setMetricScore(metricScore);
            item.setWeightSnapshot(weight);
            item.setWeightedScore(weightedScore);
            item.setDataStatus(dataStatus);
            item.setSourceSystem(sourceSystem);
            item.setSourceReferenceId(sourceReferenceId);
            item.setSourceVersion(sourceVersion);
            item.setMetricSnapshot(metricSnapshotRaw);
            item.setCreatedAt(now);
            entityItems.add(item);

            snapshotItems.add(new AssessmentSnapshotItem(item.getDimensionCode(), item.getMetricCode(),
                    item.getMetricName(), actualValue, targetValue, metricScore, weight, weightedScore,
                    dataStatus, sourceSystem, sourceReferenceId, sourceVersion, scoringMethod,
                    metricSnapshotMap));
        }

        BigDecimal assessmentScore = scoreSum.setScale(4, RoundingMode.HALF_UP);
        BigDecimal dataCompleteness = totalWeight.compareTo(BigDecimal.ZERO) <= 0 ? BigDecimal.ZERO
                : scoredWeight.multiply(new BigDecimal("100"))
                        .divide(totalWeight, 2, RoundingMode.HALF_UP);
        String riskLevel = ScmSupplierRiskConstants.levelFromScore(assessmentScore,
                rule.getLowMaxScore(), rule.getMediumMaxScore(), rule.getHighMaxScore());
        if (!missingMetricCodes.isEmpty())
        {
            riskLevel = scoredWeight.compareTo(BigDecimal.ZERO) <= 0 ? "HIGH"
                    : ScmSupplierRiskConstants.higherLevel(riskLevel, "MEDIUM");
        }

        List<ScmSupplierRiskEventAssessmentRel> rels = new ArrayList<>();
        Map<Long, HardTriggerSnapshot> matchedTriggers = new LinkedHashMap<>();
        List<ScmSupplierRiskHardTriggerRule> activeTriggers = triggerMapper.selectActiveRules();
        if (activeTriggers == null)
        {
            activeTriggers = List.of();
        }
        Long firstEventId = null;
        if (request.eventLinks() != null)
        {
            for (EventLinkInput link : request.eventLinks())
            {
                if (link == null || link.riskEventId() == null)
                {
                    throw new ServiceException("关联风险事件ID不能为空");
                }
                ScmSupplierRiskEvent event = eventMapper.selectById(link.riskEventId());
                if (event == null)
                {
                    throw new ServiceException("关联风险事件不存在", HttpStatus.NOT_FOUND);
                }
                if (firstEventId == null)
                {
                    firstEventId = event.getId();
                }
                String relationType = ScmSupplierConstants.upperOrNull(link.relationType());
                if (relationType == null)
                {
                    relationType = "CONTRIBUTING";
                }
                int includedFlag = ScmSupplierConstants.requireFlag(link.includedFlag(), "是否纳入评估",
                        ScmSupplierRiskConstants.FLAG_YES);
                ScmSupplierRiskEventAssessmentRel rel = new ScmSupplierRiskEventAssessmentRel();
                rel.setId(IdWorker.getId());
                rel.setRiskEventId(event.getId());
                rel.setRelationType(relationType);
                rel.setContributionScore(link.contributionScore());
                rel.setIncludedFlag(includedFlag);
                rel.setExclusionReason(ScmSupplierConstants.trimToNull(link.exclusionReason()));
                rel.setCreatedAt(now);
                rels.add(rel);
                if (includedFlag == 1)
                {
                    evaluateTriggers(activeTriggers, event, matchedTriggers);
                }
            }
        }
        List<HardTriggerSnapshot> hardTriggers = new ArrayList<>(matchedTriggers.values());
        for (HardTriggerSnapshot trigger : hardTriggers)
        {
            riskLevel = ScmSupplierRiskConstants.higherLevel(riskLevel, trigger.triggeredLevel());
        }
        int hardTriggerCount = hardTriggers.size();
        int hardTriggerFlag = hardTriggerCount > 0 ? ScmSupplierRiskConstants.FLAG_YES
                : ScmSupplierRiskConstants.FLAG_NO;
        String assessmentStatus = (!missingMetricCodes.isEmpty() || hardTriggerCount > 0)
                ? ScmSupplierRiskConstants.ASSESSMENT_STATUS_REVIEW_REQUIRED
                : ScmSupplierRiskConstants.ASSESSMENT_STATUS_COMPLETED;

        Long previousAssessmentId = request.previousAssessmentId();
        if (previousAssessmentId == null)
        {
            ScmSupplierRiskAssessment latest = assessmentMapper.selectLatestByTarget(targetType, targetId);
            if (latest != null)
            {
                previousAssessmentId = latest.getId();
            }
        }

        RuleThresholdSnapshot thresholds = new RuleThresholdSnapshot(rule.getLowMaxScore(),
                rule.getMediumMaxScore(), rule.getHighMaxScore(), rule.getCriticalMinScore());
        AssessmentSnapshot snapshot = new AssessmentSnapshot(targetType, targetId, request.supplierId(),
                rule.getRuleCode(), rule.getVersionNo(), assessmentType, thresholds, assessmentScore,
                riskLevel, hardTriggerFlag == 1, hardTriggerCount, dataCompleteness, missingMetricCodes,
                hardTriggers, snapshotItems, null);
        Snapshot built = ScmSupplierRiskSnapshots.buildAssessment(snapshot);

        Long assessmentId = IdWorker.getId();
        String assessmentCode = numberService.next(ScmSupplierRiskConstants.NUMBER_RULE_ASSESSMENT,
                assessmentId);
        ScmSupplierRiskAssessment assessment = new ScmSupplierRiskAssessment();
        assessment.setId(assessmentId);
        assessment.setAssessmentCode(assessmentCode);
        assessment.setTargetType(targetType);
        assessment.setTargetId(targetId);
        assessment.setSupplierId(request.supplierId());
        assessment.setRuleId(rule.getId());
        assessment.setRuleVersionNo(rule.getVersionNo());
        assessment.setAssessmentType(assessmentType);
        assessment.setAssessmentScore(assessmentScore);
        assessment.setRiskLevel(riskLevel);
        assessment.setHardTriggerFlag(hardTriggerFlag);
        assessment.setHardTriggerCount(hardTriggerCount);
        assessment.setPreviousAssessmentId(previousAssessmentId);
        assessment.setAssessmentSnapshot(built.json());
        assessment.setSnapshotSchemaVersion(ScmSupplierRiskConstants.SNAPSHOT_SCHEMA_VERSION);
        assessment.setSnapshotDigest(built.digest());
        assessment.setAssessmentStatus(assessmentStatus);
        assessment.setAssessedAt(now);
        assessment.setConfirmedBy(null);
        assessment.setConfirmedAt(null);
        assessment.setCreatedAt(now);
        try
        {
            assessmentMapper.insert(assessment);
        }
        catch (DuplicateKeyException e)
        {
            throw new ServiceException("风险评估编码已存在，请重试", HttpStatus.CONFLICT);
        }

        List<AssessmentItemVO> itemVOs = new ArrayList<>();
        for (ScmSupplierRiskAssessmentItem item : entityItems)
        {
            item.setAssessmentId(assessmentId);
            itemMapper.insert(item);
            itemVOs.add(AssessmentItemVO.from(item));
        }
        List<AssessmentEventRelVO> relVOs = new ArrayList<>();
        for (ScmSupplierRiskEventAssessmentRel rel : rels)
        {
            rel.setAssessmentId(assessmentId);
            relMapper.insert(rel);
            relVOs.add(AssessmentEventRelVO.from(rel));
        }

        if ("CRITICAL".equals(riskLevel) && request.supplierId() != null)
        {
            int openCount = suspensionMapper.countOpenByScope(request.supplierId(), "SUPPLIER",
                    request.supplierId());
            if (openCount <= 0)
            {
                createCriticalSuspension(request.supplierId(), assessmentId, firstEventId, operatorId, now);
            }
        }
        return new AssessmentDetailVO(AssessmentVO.from(assessment), itemVOs, relVOs);
    }

    @Override
    @Transactional
    public AssessmentVO confirmAssessment(Long assessmentId, Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
        ScmSupplierRiskAssessment assessment = assessmentMapper.selectByIdForUpdate(assessmentId);
        if (assessment == null)
        {
            throw new ServiceException("风险评估不存在", HttpStatus.NOT_FOUND);
        }
        String status = assessment.getAssessmentStatus();
        if (!ScmSupplierRiskConstants.ASSESSMENT_STATUS_COMPLETED.equals(status)
                && !ScmSupplierRiskConstants.ASSESSMENT_STATUS_REVIEW_REQUIRED.equals(status))
        {
            throw new ServiceException("当前风险评估状态不允许确认");
        }
        assessment.setAssessmentStatus(ScmSupplierRiskConstants.ASSESSMENT_STATUS_CONFIRMED);
        assessment.setConfirmedBy(operatorId);
        assessment.setConfirmedAt(LocalDateTime.now());
        assessmentMapper.updateById(assessment);
        return AssessmentVO.from(assessment);
    }

    private ScmSupplierRiskRule resolveRule(Long ruleId, String targetType)
    {
        if (ruleId != null)
        {
            ScmSupplierRiskRule rule = ruleMapper.selectById(ruleId);
            if (rule == null)
            {
                throw new ServiceException("风险规则不存在", HttpStatus.NOT_FOUND);
            }
            return rule;
        }
        List<ScmSupplierRiskRule> actives = ruleMapper.selectActiveByScope(targetType);
        if (actives == null || actives.isEmpty())
        {
            throw new ServiceException("未找到启用的风险评估规则");
        }
        return actives.get(0);
    }

    private static BigDecimal calculateMetricScore(String method, BigDecimal actual, BigDecimal target)
    {
        switch (method)
        {
            case "SCORE":
                return clampScore(actual);
            case "RATIO":
            {
                BigDecimal denominator = target == null ? new BigDecimal("100") : target;
                if (denominator.compareTo(BigDecimal.ZERO) <= 0)
                {
                    throw new ServiceException("比率型指标目标值必须大于0");
                }
                BigDecimal ratio = actual.multiply(new BigDecimal("100"))
                        .divide(denominator, 4, RoundingMode.HALF_UP);
                return clampScore(ratio);
            }
            case "LOWER_BETTER":
            {
                if (target == null || target.compareTo(BigDecimal.ZERO) <= 0)
                {
                    return clampScore(actual);
                }
                if (actual.compareTo(target) <= 0)
                {
                    return new BigDecimal("100.0000");
                }
                BigDecimal excess = actual.subtract(target).multiply(new BigDecimal("100"))
                        .divide(target, 4, RoundingMode.HALF_UP);
                BigDecimal result = new BigDecimal("100").subtract(excess);
                if (result.compareTo(BigDecimal.ZERO) < 0)
                {
                    result = BigDecimal.ZERO;
                }
                return result.setScale(4, RoundingMode.HALF_UP);
            }
            case "BOOLEAN":
                return actual.compareTo(BigDecimal.ZERO) > 0 ? new BigDecimal("100.0000")
                        : new BigDecimal("0.0000");
            default:
                throw new ServiceException("不支持的指标评分方法：" + method);
        }
    }

    private static BigDecimal clampScore(BigDecimal value)
    {
        if (value.compareTo(BigDecimal.ZERO) < 0)
        {
            return new BigDecimal("0.0000");
        }
        if (value.compareTo(new BigDecimal("100")) > 0)
        {
            return new BigDecimal("100.0000");
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private static void evaluateTriggers(List<ScmSupplierRiskHardTriggerRule> activeTriggers,
            ScmSupplierRiskEvent event, Map<Long, HardTriggerSnapshot> matched)
    {
        String eventType = ScmSupplierConstants.upperOrNull(event.getEventType());
        String eventLevel = ScmSupplierConstants.upperOrNull(event.getEventLevel());
        String targetType = ScmSupplierConstants.upperOrNull(event.getTargetType());
        for (ScmSupplierRiskHardTriggerRule trigger : activeTriggers)
        {
            if (trigger == null)
            {
                continue;
            }
            if (trigger.getId() != null && matched.containsKey(trigger.getId()))
            {
                continue;
            }
            String triggerEventType = ScmSupplierConstants.upperOrNull(trigger.getEventType());
            if (triggerEventType != null && !"ANY".equals(triggerEventType)
                    && !triggerEventType.equals(eventType))
            {
                continue;
            }
            String triggerTargetType = ScmSupplierConstants.upperOrNull(trigger.getTargetType());
            if (triggerTargetType != null && !"ANY".equals(triggerTargetType)
                    && !triggerTargetType.equals(targetType))
            {
                continue;
            }
            if (!ScmSupplierRiskSnapshots.matchesTriggerCondition(trigger.getTriggerCondition(),
                    eventLevel, eventType, targetType))
            {
                continue;
            }
            matched.put(trigger.getId(), new HardTriggerSnapshot(trigger.getId(),
                    trigger.getTriggerCode(), trigger.getTriggerName(), trigger.getTriggeredLevel(),
                    trigger.getActionCode(), trigger.getEmergencyFlag() != null
                            && trigger.getEmergencyFlag() == 1));
        }
    }

    private void createCriticalSuspension(Long supplierId, Long assessmentId, Long riskEventId,
            Long operatorId, LocalDateTime now)
    {
        Long suspensionId = IdWorker.getId();
        String suspensionCode = numberService.next(ScmSupplierRiskConstants.NUMBER_RULE_SUSPENSION,
                suspensionId);
        String reason = "风险评估达到CRITICAL，自动发起整体暂停审查";
        ScmSupplierSuspension suspension = new ScmSupplierSuspension();
        suspension.setId(suspensionId);
        suspension.setSuspensionCode(suspensionCode);
        suspension.setSupplierId(supplierId);
        suspension.setSuspensionScope("SUPPLIER");
        suspension.setTargetType("SUPPLIER");
        suspension.setTargetId(supplierId);
        suspension.setSuspensionReasonType("RISK_CRITICAL");
        suspension.setRiskEventId(riskEventId);
        suspension.setRiskAssessmentId(assessmentId);
        suspension.setSuspensionStatus(ScmSupplierRiskConstants.SUSPENSION_STATUS_PENDING_APPROVAL);
        suspension.setApprovalRequired(ScmSupplierRiskConstants.FLAG_YES);
        suspension.setSuspendedAt(null);
        suspension.setSuspensionReason(reason);
        suspension.setCreatedBy(operatorId);
        suspension.setCreatedAt(now);
        suspensionMapper.insert(suspension);

        ScmSupplierSuspensionHistory history = new ScmSupplierSuspensionHistory();
        history.setId(IdWorker.getId());
        history.setSuspensionId(suspensionId);
        history.setTransitionNo(1);
        history.setOldStatus(null);
        history.setNewStatus(ScmSupplierRiskConstants.SUSPENSION_STATUS_PENDING_APPROVAL);
        history.setOperationType("CREATE");
        history.setOperatorId(operatorId);
        history.setOperationReason(reason);
        history.setOperatedAt(now);
        historyMapper.insert(history);
    }

    private static AssessmentDetailVO detailOf(ScmSupplierRiskAssessment assessment,
            List<ScmSupplierRiskAssessmentItem> items, List<ScmSupplierRiskEventAssessmentRel> rels)
    {
        List<AssessmentItemVO> itemVOs = items == null ? List.of()
                : items.stream().map(AssessmentItemVO::from).toList();
        List<AssessmentEventRelVO> relVOs = rels == null ? List.of()
                : rels.stream().map(AssessmentEventRelVO::from).toList();
        return new AssessmentDetailVO(AssessmentVO.from(assessment), itemVOs, relVOs);
    }
}
