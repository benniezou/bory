package com.bory.scm.supplier.performance.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAdjustment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceMetric;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRule;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceRuleItem;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceSnapshot;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AdjustmentReviewRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.AssessmentCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.MetricInput;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleCreateRequest;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.RuleItemInput;
import com.bory.scm.supplier.performance.dto.ScmSupplierPerformanceDtos.SnapshotInput;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceAdjustmentMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceAssessmentMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceMetricMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceRuleItemMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceRuleMapper;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceSnapshotMapper;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AdjustmentVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AssessmentDetailVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.AssessmentVO;
import com.bory.scm.supplier.performance.vo.ScmSupplierPerformanceVOs.RuleDetailVO;

class ScmSupplierPerformanceServiceImplTest
{
    private ScmSupplierPerformanceRuleMapper ruleMapper;
    private ScmSupplierPerformanceRuleItemMapper ruleItemMapper;
    private ScmSupplierPerformanceAssessmentMapper assessmentMapper;
    private ScmSupplierPerformanceMetricMapper metricMapper;
    private ScmSupplierPerformanceSnapshotMapper snapshotMapper;
    private ScmSupplierPerformanceAdjustmentMapper adjustmentMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private ScmSupplierPerformanceServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierPerformanceRule.class);
        initTableInfo(ScmSupplierPerformanceRuleItem.class);
        initTableInfo(ScmSupplierPerformanceAssessment.class);
        initTableInfo(ScmSupplierPerformanceMetric.class);
        initTableInfo(ScmSupplierPerformanceSnapshot.class);
        initTableInfo(ScmSupplierPerformanceAdjustment.class);
        ruleMapper = mock(ScmSupplierPerformanceRuleMapper.class);
        ruleItemMapper = mock(ScmSupplierPerformanceRuleItemMapper.class);
        assessmentMapper = mock(ScmSupplierPerformanceAssessmentMapper.class);
        metricMapper = mock(ScmSupplierPerformanceMetricMapper.class);
        snapshotMapper = mock(ScmSupplierPerformanceSnapshotMapper.class);
        adjustmentMapper = mock(ScmSupplierPerformanceAdjustmentMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        when(ruleMapper.insert(any(ScmSupplierPerformanceRule.class))).thenReturn(1);
        when(ruleMapper.updateById(any(ScmSupplierPerformanceRule.class))).thenReturn(1);
        when(ruleItemMapper.insert(any(ScmSupplierPerformanceRuleItem.class))).thenReturn(1);
        when(assessmentMapper.insert(any(ScmSupplierPerformanceAssessment.class))).thenReturn(1);
        when(assessmentMapper.updateById(any(ScmSupplierPerformanceAssessment.class))).thenReturn(1);
        when(metricMapper.insert(any(ScmSupplierPerformanceMetric.class))).thenReturn(1);
        when(snapshotMapper.insert(any(ScmSupplierPerformanceSnapshot.class))).thenReturn(1);
        when(adjustmentMapper.insert(any(ScmSupplierPerformanceAdjustment.class))).thenReturn(1);
        when(adjustmentMapper.updateById(any(ScmSupplierPerformanceAdjustment.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_PERFORMANCE_ASSESSMENT"), anyLong()))
                .thenReturn("SCM-PA-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_PERFORMANCE_ADJUSTMENT"), anyLong()))
                .thenReturn("SCM-PADJ-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierPerformanceServiceImpl(ruleMapper, ruleItemMapper, assessmentMapper,
                metricMapper, snapshotMapper, adjustmentMapper, supplierMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static RuleItemInput item(String dimension, String metric, String weight, String missing)
    {
        return new RuleItemInput(dimension, metric, metric + "名称", new BigDecimal(weight), "SCORE",
                new BigDecimal("100"), null, null, null, "QMS", null, missing, 1, null);
    }

    private static RuleItemInput scoreItem(String dimension, String metric, String weight,
            String missingStrategy)
    {
        return new RuleItemInput(dimension, metric, metric + "名称", new BigDecimal(weight), "SCORE",
                new BigDecimal("100"), new BigDecimal("70"), new BigDecimal("80"),
                new BigDecimal("95"), "QMS", null, missingStrategy, 1, null);
    }

    private static RuleCreateRequest ruleRequest(String code, String minCompleteness, int allowPartial,
            List<RuleItemInput> items)
    {
        return new RuleCreateRequest(code, "供应商绩效默认规则", "SUPPLIER", "ALL", "QUARTERLY",
                new BigDecimal(minCompleteness), allowPartial, LocalDateTime.of(2026, 12, 23, 8, 0), null,
                "默认五维规则", items);
    }

    private static ScmSupplierPerformanceRule activeRule(Long id, String minCompleteness, int allowPartial)
    {
        ScmSupplierPerformanceRule rule = new ScmSupplierPerformanceRule();
        rule.setId(id);
        rule.setRuleCode("SUPPLIER_DEFAULT_PERFORMANCE_RULE");
        rule.setRuleName("默认绩效规则");
        rule.setVersionNo(2);
        rule.setAssessmentScope("SUPPLIER");
        rule.setBusinessScopeCode("ALL");
        rule.setAssessmentCycle("QUARTERLY");
        rule.setMinimumCompleteness(new BigDecimal(minCompleteness));
        rule.setAllowPartialAssessment(allowPartial);
        rule.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        rule.setRuleStatus("ACTIVE");
        rule.setCreatedBy(1L);
        rule.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return rule;
    }

    private static ScmSupplierPerformanceRuleItem metricItem(String id, String dimension, String metric,
            String weight, String missing)
    {
        ScmSupplierPerformanceRuleItem item = new ScmSupplierPerformanceRuleItem();
        item.setId(Long.parseLong(id));
        item.setRuleId(5L);
        item.setDimensionCode(dimension);
        item.setMetricCode(metric);
        item.setMetricName(metric + "名称");
        item.setMetricWeight(new BigDecimal(weight));
        item.setScoringMethod("SCORE");
        item.setTargetValue(new BigDecimal("100"));
        item.setWarningThreshold(new BigDecimal("70"));
        item.setQualifiedThreshold(new BigDecimal("80"));
        item.setExcellentThreshold(new BigDecimal("95"));
        item.setDataSource("QMS");
        item.setMissingStrategy(missing);
        item.setIsEnabled(1);
        item.setSortOrder(1);
        item.setCreatedAt(LocalDateTime.now());
        return item;
    }

    private static MetricInput metric(String code, String actual, String status)
    {
        return new MetricInput(null, code, actual == null ? null : new BigDecimal(actual), status, "QMS",
                null, "REF-" + code, "v1", null);
    }

    @Test
    void createRuleValidatesWeightsDimensionsAndPersistsDraftVersion()
    {
        when(ruleMapper.selectMaxVersionNo("SUPPLIER_DEFAULT_PERFORMANCE_RULE")).thenReturn(1);
        RuleCreateRequest request = ruleRequest("supplier_default_performance_rule", "0.8", 1, List.of(
                scoreItem("QUALITY", "QUALITY_RATE", "0.30", "REVIEW_REQUIRED"),
                scoreItem("DELIVERY", "ON_TIME_RATE", "0.30", "EXCLUDE"),
                scoreItem("COST", "COST_SCORE", "0.20", "EXCLUDE"),
                scoreItem("SERVICE", "SERVICE_SCORE", "0.10", "EXCLUDE"),
                scoreItem("COOPERATION", "COOP_SCORE", "0.10", "EXCLUDE")));

        RuleDetailVO result = service.createRule(request, 9L);

        ArgumentCaptor<ScmSupplierPerformanceRule> ruleCap = ArgumentCaptor.forClass(
                ScmSupplierPerformanceRule.class);
        verify(ruleMapper).insert(ruleCap.capture());
        ScmSupplierPerformanceRule rule = ruleCap.getValue();
        assertNotNull(rule.getId());
        assertEquals("SUPPLIER_DEFAULT_PERFORMANCE_RULE", rule.getRuleCode());
        assertEquals(2, rule.getVersionNo());
        assertEquals("DRAFT", rule.getRuleStatus());
        assertEquals("SUPPLIER", rule.getAssessmentScope());
        assertEquals("QUARTERLY", rule.getAssessmentCycle());
        assertEquals(new BigDecimal("0.8"), rule.getMinimumCompleteness());
        assertEquals(1, rule.getAllowPartialAssessment());
        assertEquals(9L, rule.getCreatedBy());
        assertNotNull(rule.getCreatedAt());
        assertEquals("DRAFT", result.rule().ruleStatus());
        assertEquals(5, result.items().size());

        ArgumentCaptor<ScmSupplierPerformanceRuleItem> itemCap = ArgumentCaptor.forClass(
                ScmSupplierPerformanceRuleItem.class);
        verify(ruleItemMapper, times(5)).insert(itemCap.capture());
        ScmSupplierPerformanceRuleItem first = itemCap.getAllValues().get(0);
        assertEquals(rule.getId(), first.getRuleId());
        assertEquals("QUALITY", first.getDimensionCode());
        assertEquals("QUALITY_RATE", first.getMetricCode());
        assertEquals(1, first.getSortOrder());
        assertEquals(5, itemCap.getAllValues().get(4).getSortOrder());

        ServiceException weight = assertThrows(ServiceException.class,
                () -> service.createRule(ruleRequest("R1", "0.8", 1, List.of(
                        scoreItem("QUALITY", "Q1", "0.50", "EXCLUDE"))), 9L));
        assertEquals("指标权重合计必须等于1", weight.getMessage());

        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createRule(ruleRequest("R1", "0.8", 1, List.of(
                        scoreItem("QUALITY", "Q1", "0.50", "EXCLUDE"),
                        scoreItem("QUALITY", "Q1", "0.50", "EXCLUDE"))), 9L));
        assertEquals("同一规则内指标不能重复：QUALITY/Q1", duplicate.getMessage());

        ServiceException dimension = assertThrows(ServiceException.class,
                () -> service.createRule(ruleRequest("R1", "0.8", 1, List.of(
                        scoreItem("UNKNOWN", "Q1", "1.0", "EXCLUDE"))), 9L));
        assertEquals("指标维度取值不合法：UNKNOWN", dimension.getMessage());

        ServiceException empty = assertThrows(ServiceException.class,
                () -> service.createRule(ruleRequest("R1", "0.8", 1, List.of()), 9L));
        assertEquals("绩效评价指标不能为空", empty.getMessage());
    }

    @Test
    void activateRuleSupersedesPreviousActiveVersion()
    {
        ScmSupplierPerformanceRule draft = activeRule(2L, "0.8", 1);
        draft.setRuleStatus("DRAFT");
        ScmSupplierPerformanceRule old = activeRule(1L, "0.8", 1);
        ScmSupplierPerformanceRuleItem item = metricItem("501", "QUALITY", "QUALITY_RATE", "1.0",
                "EXCLUDE");
        when(ruleMapper.selectByIdForUpdate(2L)).thenReturn(draft);
        when(ruleMapper.selectActiveByCodeForUpdate("SUPPLIER_DEFAULT_PERFORMANCE_RULE"))
                .thenReturn(List.of(old));
        when(ruleItemMapper.selectByRuleId(2L)).thenReturn(List.of(item));

        RuleDetailVO result = service.activateRule(2L, 9L);

        assertEquals("ACTIVE", draft.getRuleStatus());
        assertEquals("SUPERSEDED", old.getRuleStatus());
        verify(ruleMapper).updateById(old);
        verify(ruleMapper).updateById(draft);
        assertEquals("ACTIVE", result.rule().ruleStatus());

        draft.setRuleStatus("ACTIVE");
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.activateRule(2L, 9L));
        assertEquals("仅草稿状态的绩效规则允许启用", error.getMessage());
    }

    @Test
    void createAssessmentCalculatesWeightedScoresAndFreezesRuleSnapshot()
    {
        ScmSupplierPerformanceRule rule = activeRule(5L, "0.8", 1);
        when(ruleMapper.selectById(5L)).thenReturn(rule);
        when(ruleItemMapper.selectByRuleId(5L)).thenReturn(List.of(
                metricItem("501", "QUALITY", "QUALITY_RATE", "0.30", "REVIEW_REQUIRED"),
                metricItem("502", "DELIVERY", "ON_TIME_RATE", "0.30", "EXCLUDE"),
                metricItem("503", "COST", "COST_SCORE", "0.20", "EXCLUDE"),
                metricItem("504", "SERVICE", "SERVICE_SCORE", "0.10", "EXCLUDE"),
                metricItem("505", "COOPERATION", "COOP_SCORE", "0.10", "EXCLUDE")));
        when(assessmentMapper.selectPreviousApproved(eq(10L), eq("SUPPLIER"), eq("ALL"),
                eq(LocalDate.of(2026, 10, 1)))).thenReturn(77L);

        AssessmentCreateRequest request = new AssessmentCreateRequest(10L, "SUPPLIER", null, "QUARTERLY",
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31), 5L, List.of(
                        metric("QUALITY_RATE", "92", "VALID"),
                        metric("ON_TIME_RATE", "84", "VALID"),
                        metric("COST_SCORE", "78", "VALID"),
                        metric("SERVICE_SCORE", "90", "VALID"),
                        metric("COOP_SCORE", "80", "VALID")),
                List.of(new SnapshotInput("QUALITY_RATE", "QMS", "INSPECTION", "QMS-1", "v1", null,
                        1, null, new BigDecimal("92"), new BigDecimal("92"), "{\"batch\":1}")));

        AssessmentDetailVO result = service.createAssessment(request, 9L);

        ArgumentCaptor<ScmSupplierPerformanceAssessment> cap = ArgumentCaptor.forClass(
                ScmSupplierPerformanceAssessment.class);
        verify(assessmentMapper).insert(cap.capture());
        ScmSupplierPerformanceAssessment assessment = cap.getValue();
        assertNotNull(assessment.getId());
        assertEquals("SCM-PA-202612-000001", assessment.getAssessmentCode());
        assertEquals(10L, assessment.getSupplierId());
        assertEquals("SUPPLIER", assessment.getAssessmentScope());
        assertEquals("ALL", assessment.getBusinessScopeCode());
        assertEquals("QUARTERLY", assessment.getAssessmentCycle());
        assertEquals(5L, assessment.getRuleId());
        assertEquals(2, assessment.getRuleVersionNo());
        assertEquals(0, new BigDecimal("92").compareTo(assessment.getQualityScore()));
        assertEquals(0, new BigDecimal("84").compareTo(assessment.getDeliveryScore()));
        assertEquals(0, new BigDecimal("78").compareTo(assessment.getCostScore()));
        assertEquals(0, new BigDecimal("90").compareTo(assessment.getServiceScore()));
        assertEquals(0, new BigDecimal("80").compareTo(assessment.getCooperationScore()));
        assertEquals(0, new BigDecimal("85.4000").compareTo(assessment.getTotalScore()));
        assertEquals("B", assessment.getPerformanceGrade());
        assertEquals(0, new BigDecimal("1.0000").compareTo(assessment.getDataCompleteness()));
        assertEquals(5, assessment.getIncludedMetricCount());
        assertEquals(0, assessment.getExcludedMetricCount());
        assertEquals(77L, assessment.getPreviousAssessmentId());
        assertEquals("COMPLETED", assessment.getAssessmentStatus());
        assertNotNull(assessment.getAssessedAt());
        assertNotNull(assessment.getCreatedAt());
        assertNull(assessment.getReviewedBy());
        assertNull(assessment.getConfirmedAt());
        verify(numberService).next("SCM_SUPPLIER_PERFORMANCE_ASSESSMENT", assessment.getId());

        verify(metricMapper, times(5)).insert(any(ScmSupplierPerformanceMetric.class));
        ArgumentCaptor<ScmSupplierPerformanceSnapshot> snapCap = ArgumentCaptor.forClass(
                ScmSupplierPerformanceSnapshot.class);
        verify(snapshotMapper).insert(snapCap.capture());
        assertEquals(assessment.getId(), snapCap.getValue().getAssessmentId());
        assertNotNull(snapCap.getValue().getCollectionBatchId());
        assertEquals("QMS-1", snapCap.getValue().getSourceReferenceId());
        assertEquals(1, snapCap.getValue().getIncludedFlag());
        assertEquals("B", result.assessment().performanceGrade());
        assertEquals(5, result.metrics().size());
        assertEquals(1, result.snapshots().size());
    }

    @Test
    void createAssessmentExcludesNoDataInsteadOfZeroAndEnforcesCompletenessRules()
    {
        ScmSupplierPerformanceRule rule = activeRule(5L, "0.5", 1);
        when(ruleMapper.selectById(5L)).thenReturn(rule);
        when(ruleItemMapper.selectByRuleId(5L)).thenReturn(List.of(
                metricItem("501", "QUALITY", "QUALITY_RATE", "0.60", "EXCLUDE"),
                metricItem("502", "DELIVERY", "ON_TIME_RATE", "0.40", "EXCLUDE")));
        AssessmentCreateRequest partial = new AssessmentCreateRequest(10L, "SUPPLIER", "ALL",
                "QUARTERLY", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31), 5L,
                List.of(metric("QUALITY_RATE", "80", "VALID"), metric("ON_TIME_RATE", null, "NO_DATA")),
                List.of());

        AssessmentDetailVO result = service.createAssessment(partial, 9L);

        assertEquals(0, new BigDecimal("80.0000").compareTo(result.assessment().totalScore()));
        assertEquals("B", result.assessment().performanceGrade());
        assertEquals(0, new BigDecimal("0.6000").compareTo(result.assessment().dataCompleteness()));
        assertEquals(1, result.assessment().includedMetricCount());
        assertEquals(1, result.assessment().excludedMetricCount());
        assertEquals("COMPLETED", result.assessment().assessmentStatus());
        assertNull(result.assessment().deliveryScore());

        when(ruleItemMapper.selectByRuleId(5L)).thenReturn(List.of(
                metricItem("501", "QUALITY", "QUALITY_RATE", "0.60", "EXCLUDE"),
                metricItem("502", "DELIVERY", "ON_TIME_RATE", "0.40", "REVIEW_REQUIRED")));
        AssessmentDetailVO review = service.createAssessment(partial, 9L);
        assertEquals("REVIEW_REQUIRED", review.assessment().assessmentStatus());
        assertEquals(0, new BigDecimal("80.0000").compareTo(review.assessment().totalScore()));

        ScmSupplierPerformanceRule strictRule = activeRule(5L, "0.8", 1);
        when(ruleMapper.selectById(5L)).thenReturn(strictRule);
        ServiceException min = assertThrows(ServiceException.class,
                () -> service.createAssessment(partial, 9L));
        assertEquals("数据完整度低于绩效规则最低完整度要求", min.getMessage());

        ScmSupplierPerformanceRule noPartialRule = activeRule(5L, "0.5", 0);
        when(ruleMapper.selectById(5L)).thenReturn(noPartialRule);
        when(ruleItemMapper.selectByRuleId(5L)).thenReturn(List.of(
                metricItem("501", "QUALITY", "QUALITY_RATE", "0.60", "EXCLUDE"),
                metricItem("502", "DELIVERY", "ON_TIME_RATE", "0.40", "EXCLUDE")));
        ServiceException noPartial = assertThrows(ServiceException.class,
                () -> service.createAssessment(partial, 9L));
        assertEquals("绩效规则不允许部分评价", noPartial.getMessage());
    }

    @Test
    void confirmAndVoidAssessmentFreezeFormalRecordAndRejectDuplicatePeriod()
    {
        ScmSupplierPerformanceAssessment assessment = new ScmSupplierPerformanceAssessment();
        assessment.setId(50L);
        assessment.setSupplierId(10L);
        assessment.setAssessmentScope("SUPPLIER");
        assessment.setBusinessScopeCode("ALL");
        assessment.setPeriodStart(LocalDate.of(2026, 10, 1));
        assessment.setPeriodEnd(LocalDate.of(2026, 12, 31));
        assessment.setAssessmentStatus("COMPLETED");
        assessment.setTotalScore(new BigDecimal("85.4"));
        assessment.setPerformanceGrade("B");
        when(assessmentMapper.selectByIdForUpdate(50L)).thenReturn(assessment);

        AssessmentVO confirmed = service.confirmAssessment(50L, 9L);

        assertEquals("APPROVED", assessment.getAssessmentStatus());
        assertEquals(9L, assessment.getReviewedBy());
        assertNotNull(assessment.getReviewedAt());
        assertNotNull(assessment.getConfirmedAt());
        assertEquals("APPROVED", confirmed.assessmentStatus());
        verify(assessmentMapper).updateById(assessment);

        ServiceException again = assertThrows(ServiceException.class,
                () -> service.confirmAssessment(50L, 9L));
        assertEquals("仅计算完成或待复核的绩效评价允许确认", again.getMessage());

        ScmSupplierPerformanceAssessment duplicate = new ScmSupplierPerformanceAssessment();
        duplicate.setId(51L);
        duplicate.setAssessmentStatus("COMPLETED");
        when(assessmentMapper.selectByIdForUpdate(51L)).thenReturn(duplicate);
        when(assessmentMapper.updateById(duplicate)).thenThrow(new DuplicateKeyException("dup"));
        ServiceException conflict = assertThrows(ServiceException.class,
                () -> service.confirmAssessment(51L, 9L));
        assertEquals("该供应商同范围周期已存在正式有效评价", conflict.getMessage());

        AssessmentVO voided = service.voidAssessment(50L, 9L);
        assertEquals("VOIDED", voided.assessmentStatus());
        assertEquals(1, assessment.getIsVoided());
    }

    @Test
    void adjustmentKeepsObjectiveMetricUntouchedAndRequiresReview()
    {
        ScmSupplierPerformanceAssessment assessment = new ScmSupplierPerformanceAssessment();
        assessment.setId(50L);
        assessment.setSupplierId(10L);
        assessment.setAssessmentStatus("COMPLETED");
        when(assessmentMapper.selectByIdForUpdate(50L)).thenReturn(assessment);
        ScmSupplierPerformanceMetric metric = new ScmSupplierPerformanceMetric();
        metric.setId(500L);
        metric.setAssessmentId(50L);
        metric.setMetricCode("QUALITY_RATE");
        metric.setActualValue(new BigDecimal("92"));
        when(metricMapper.selectById(500L)).thenReturn(metric);

        AdjustmentVO created = service.createAdjustment(new AdjustmentCreateRequest(50L, 500L,
                "METRIC_ADJUSTMENT", new BigDecimal("92"), new BigDecimal("95"), "复核原始检验记录",
                777L), 9L);

        ArgumentCaptor<ScmSupplierPerformanceAdjustment> cap = ArgumentCaptor.forClass(
                ScmSupplierPerformanceAdjustment.class);
        verify(adjustmentMapper).insert(cap.capture());
        ScmSupplierPerformanceAdjustment adjustment = cap.getValue();
        assertEquals("SCM-PADJ-202612-000001", adjustment.getAdjustmentCode());
        assertEquals("PENDING", adjustment.getAdjustmentStatus());
        assertEquals(9L, adjustment.getApplicantId());
        assertEquals(0, new BigDecimal("92").compareTo(adjustment.getOriginalValue()));
        assertEquals(0, new BigDecimal("95").compareTo(adjustment.getAdjustedValue()));
        assertEquals("复核原始检验记录", adjustment.getAdjustmentReason());
        assertEquals(777L, adjustment.getEvidenceFileId());
        assertEquals(0, new BigDecimal("92").compareTo(metric.getActualValue()));
        verify(metricMapper, never()).updateById(any(ScmSupplierPerformanceMetric.class));
        assertEquals("PENDING", created.adjustmentStatus());

        assessment.setAssessmentStatus("APPROVED");
        ServiceException locked = assertThrows(ServiceException.class,
                () -> service.createAdjustment(new AdjustmentCreateRequest(50L, 500L,
                        "METRIC_ADJUSTMENT", new BigDecimal("92"), new BigDecimal("95"), "调整", null), 9L));
        assertEquals("已确认或作废的绩效评价不能直接调整，请重新评价", locked.getMessage());

        ScmSupplierPerformanceAdjustment pending = new ScmSupplierPerformanceAdjustment();
        pending.setId(600L);
        pending.setAssessmentId(50L);
        pending.setAdjustmentStatus("PENDING");
        pending.setAdjustedValue(new BigDecimal("95"));
        when(adjustmentMapper.selectByIdForUpdate(600L)).thenReturn(pending);

        ServiceException badDecision = assertThrows(ServiceException.class,
                () -> service.reviewAdjustment(600L, new AdjustmentReviewRequest("MAYBE"), 9L));
        assertEquals("调整审核结果取值不合法：MAYBE", badDecision.getMessage());

        AdjustmentVO reviewed = service.reviewAdjustment(600L,
                new AdjustmentReviewRequest("APPROVED"), 9L);
        assertEquals("APPROVED", pending.getAdjustmentStatus());
        assertEquals(9L, pending.getReviewedBy());
        assertNotNull(pending.getReviewedAt());
        assertEquals("APPROVED", reviewed.adjustmentStatus());
        verify(metricMapper, never()).updateById(any(ScmSupplierPerformanceMetric.class));
    }
}
