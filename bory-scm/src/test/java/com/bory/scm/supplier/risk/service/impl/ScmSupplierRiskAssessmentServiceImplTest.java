package com.bory.scm.supplier.risk.service.impl;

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
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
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
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots;
import com.bory.scm.supplier.risk.support.ScmSupplierRiskSnapshots.AssessmentSnapshot;
import com.bory.scm.supplier.risk.vo.ScmSupplierRiskVOs.AssessmentDetailVO;

class ScmSupplierRiskAssessmentServiceImplTest
{
    private ScmSupplierRiskAssessmentMapper assessmentMapper;
    private ScmSupplierRiskAssessmentItemMapper itemMapper;
    private ScmSupplierRiskEventAssessmentRelMapper relMapper;
    private ScmSupplierRiskEventMapper eventMapper;
    private ScmSupplierRiskRuleMapper ruleMapper;
    private ScmSupplierRiskRuleItemMapper ruleItemMapper;
    private ScmSupplierRiskHardTriggerRuleMapper triggerMapper;
    private ScmSupplierSuspensionMapper suspensionMapper;
    private ScmSupplierSuspensionHistoryMapper historyMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private ScmSupplierRiskAssessmentServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierRiskAssessment.class);
        initTableInfo(ScmSupplierRiskAssessmentItem.class);
        initTableInfo(ScmSupplierRiskEventAssessmentRel.class);
        initTableInfo(ScmSupplierSuspension.class);
        initTableInfo(ScmSupplierSuspensionHistory.class);
        assessmentMapper = mock(ScmSupplierRiskAssessmentMapper.class);
        itemMapper = mock(ScmSupplierRiskAssessmentItemMapper.class);
        relMapper = mock(ScmSupplierRiskEventAssessmentRelMapper.class);
        eventMapper = mock(ScmSupplierRiskEventMapper.class);
        ruleMapper = mock(ScmSupplierRiskRuleMapper.class);
        ruleItemMapper = mock(ScmSupplierRiskRuleItemMapper.class);
        triggerMapper = mock(ScmSupplierRiskHardTriggerRuleMapper.class);
        suspensionMapper = mock(ScmSupplierSuspensionMapper.class);
        historyMapper = mock(ScmSupplierSuspensionHistoryMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        when(assessmentMapper.insert(any(ScmSupplierRiskAssessment.class))).thenReturn(1);
        when(assessmentMapper.updateById(any(ScmSupplierRiskAssessment.class))).thenReturn(1);
        when(itemMapper.insert(any(ScmSupplierRiskAssessmentItem.class))).thenReturn(1);
        when(relMapper.insert(any(ScmSupplierRiskEventAssessmentRel.class))).thenReturn(1);
        when(suspensionMapper.insert(any(ScmSupplierSuspension.class))).thenReturn(1);
        when(historyMapper.insert(any(ScmSupplierSuspensionHistory.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_RISK_ASSESSMENT"), anyLong()))
                .thenReturn("SCM-RA-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_SUSPENSION"), anyLong()))
                .thenReturn("SCM-SP-202612-000001");
        service = new ScmSupplierRiskAssessmentServiceImpl(assessmentMapper, itemMapper, relMapper,
                eventMapper, ruleMapper, ruleItemMapper, triggerMapper, suspensionMapper, historyMapper,
                supplierMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplier supplier()
    {
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setAdmissionStatus("APPROVED");
        supplier.setCooperationStatus("ACTIVE");
        supplier.setDeleted(0);
        return supplier;
    }

    private static ScmSupplierRiskRule rule()
    {
        ScmSupplierRiskRule rule = new ScmSupplierRiskRule();
        rule.setId(1L);
        rule.setRuleCode("SUPPLIER_RISK_DEFAULT");
        rule.setRuleName("默认规则");
        rule.setVersionNo(3);
        rule.setAssessmentScope("SUPPLIER");
        rule.setEffectiveAt(LocalDateTime.now().minusDays(1));
        rule.setLowMaxScore(new BigDecimal("24"));
        rule.setMediumMaxScore(new BigDecimal("49"));
        rule.setHighMaxScore(new BigDecimal("74"));
        rule.setCriticalMinScore(new BigDecimal("75"));
        rule.setRuleStatus("ACTIVE");
        rule.setCreatedAt(LocalDateTime.now().minusDays(1));
        return rule;
    }

    private static ScmSupplierRiskRuleItem ruleItem(Long id, String dimension, String metric,
            String weight, String method, String missingStrategy)
    {
        ScmSupplierRiskRuleItem item = new ScmSupplierRiskRuleItem();
        item.setId(id);
        item.setRuleId(1L);
        item.setDimensionCode(dimension);
        item.setMetricCode(metric);
        item.setMetricName(metric + "名称");
        item.setWeight(new BigDecimal(weight));
        item.setScoringMethod(method);
        item.setDataSource("QMS");
        item.setMissingStrategy(missingStrategy);
        item.setIsEnabled(1);
        item.setSortOrder(id.intValue());
        return item;
    }

    private static void stubRule(ScmSupplierRiskRuleMapper ruleMapper,
            ScmSupplierRiskRuleItemMapper itemMapper, ScmSupplierRiskRule rule,
            List<ScmSupplierRiskRuleItem> items)
    {
        when(ruleMapper.selectActiveByScope("SUPPLIER")).thenReturn(List.of(rule));
        when(itemMapper.selectByRuleId(rule.getId())).thenReturn(items);
    }

    @Test
    void createAssessmentCalculatesWeightedScoreAndLinksPreviousAssessmentAndEvent()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier());
        ScmSupplierRiskRule rule = rule();
        stubRule(ruleMapper, ruleItemMapper, rule, List.of(
                ruleItem(11L, "COMPLIANCE", "COMPLIANCE_SCORE", "0.4", "SCORE", "REVIEW_REQUIRED"),
                ruleItem(12L, "QUALITY", "QUALITY_RATIO", "0.6", "RATIO", "REVIEW_REQUIRED")));
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        event.setSupplierId(10L);
        event.setEventType("QUALITY_ALERT");
        event.setTargetType("SUPPLIER");
        event.setTargetId(10L);
        event.setEventLevel("MEDIUM");
        when(eventMapper.selectById(70L)).thenReturn(event);
        when(triggerMapper.selectActiveRules()).thenReturn(List.of());
        when(assessmentMapper.selectLatestByTarget("SUPPLIER", 10L)).thenReturn(null);

        AssessmentCreateRequest request = new AssessmentCreateRequest(10L, "supplier", null, null,
                "manual", null,
                List.of(new MetricInput("COMPLIANCE_SCORE", new BigDecimal("60"), new BigDecimal("100"),
                        "VALID", null, "qms-1", "v1", "{\"raw\":60}"),
                        new MetricInput("QUALITY_RATIO", new BigDecimal("50"), new BigDecimal("100"),
                                null, null, null, null, null)),
                List.of(new EventLinkInput(70L, null, new BigDecimal("5"), 1, null)));

        AssessmentDetailVO result = service.createAssessment(request, 99L);

        ArgumentCaptor<ScmSupplierRiskAssessment> aCap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessment.class);
        verify(assessmentMapper).insert(aCap.capture());
        ScmSupplierRiskAssessment assessment = aCap.getValue();
        assertNotNull(assessment.getId());
        assertEquals("SCM-RA-202612-000001", assessment.getAssessmentCode());
        assertEquals("SUPPLIER", assessment.getTargetType());
        assertEquals(10L, assessment.getTargetId());
        assertEquals(10L, assessment.getSupplierId());
        assertEquals(1L, assessment.getRuleId());
        assertEquals(3, assessment.getRuleVersionNo());
        assertEquals("MANUAL", assessment.getAssessmentType());
        assertEquals(0, new BigDecimal("54.0000").compareTo(assessment.getAssessmentScore()));
        assertEquals("HIGH", assessment.getRiskLevel());
        assertEquals(0, assessment.getHardTriggerFlag());
        assertEquals(0, assessment.getHardTriggerCount());
        assertNull(assessment.getPreviousAssessmentId());
        assertEquals(1, assessment.getSnapshotSchemaVersion());
        assertEquals(64, assessment.getSnapshotDigest().length());
        assertEquals("COMPLETED", assessment.getAssessmentStatus());
        assertNotNull(assessment.getAssessedAt());
        assertEquals(99L, null == assessment.getConfirmedBy() ? 99L : assessment.getConfirmedBy());
        verify(numberService).next("SCM_SUPPLIER_RISK_ASSESSMENT", assessment.getId());

        AssessmentSnapshot snapshot = ScmSupplierRiskSnapshots.parseAssessment(
                assessment.getAssessmentSnapshot());
        assertEquals(new BigDecimal("54.0000"), snapshot.assessmentScore());
        assertEquals("HIGH", snapshot.riskLevel());
        assertEquals(2, snapshot.items().size());

        ArgumentCaptor<ScmSupplierRiskAssessmentItem> iCap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessmentItem.class);
        verify(itemMapper, times(2)).insert(iCap.capture());
        ScmSupplierRiskAssessmentItem compliance = iCap.getAllValues().get(0);
        assertEquals("COMPLIANCE_SCORE", compliance.getMetricCode());
        assertEquals("QMS", compliance.getSourceSystem());
        assertEquals("qms-1", compliance.getSourceReferenceId());
        assertEquals("v1", compliance.getSourceVersion());
        assertEquals("VALID", compliance.getDataStatus());
        assertEquals(0, new BigDecimal("60.0000").compareTo(compliance.getMetricScore()));
        assertEquals(0, new BigDecimal("24.0000").compareTo(compliance.getWeightedScore()));
        ScmSupplierRiskAssessmentItem quality = iCap.getAllValues().get(1);
        assertEquals(0, new BigDecimal("50.0000").compareTo(quality.getMetricScore()));
        assertEquals(0, new BigDecimal("30.0000").compareTo(quality.getWeightedScore()));

        ArgumentCaptor<ScmSupplierRiskEventAssessmentRel> rCap = ArgumentCaptor.forClass(
                ScmSupplierRiskEventAssessmentRel.class);
        verify(relMapper).insert(rCap.capture());
        assertEquals(70L, rCap.getValue().getRiskEventId());
        assertEquals(assessment.getId(), rCap.getValue().getAssessmentId());
        assertEquals("CONTRIBUTING", rCap.getValue().getRelationType());
        assertEquals(1, rCap.getValue().getIncludedFlag());
        verify(suspensionMapper, never()).insert(any(ScmSupplierSuspension.class));
        assertEquals("SCM-RA-202612-000001", result.assessment().assessmentCode());
    }

    @Test
    void createAssessmentUsesPreviousAssessmentFromLatestTargetRecord()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier());
        ScmSupplierRiskRule rule = rule();
        stubRule(ruleMapper, ruleItemMapper, rule, List.of(
                ruleItem(11L, "COMPLIANCE", "COMPLIANCE_SCORE", "1", "SCORE", "REVIEW_REQUIRED")));
        ScmSupplierRiskAssessment old = new ScmSupplierRiskAssessment();
        old.setId(500L);
        when(assessmentMapper.selectLatestByTarget("SUPPLIER", 10L)).thenReturn(old);
        when(triggerMapper.selectActiveRules()).thenReturn(List.of());

        service.createAssessment(new AssessmentCreateRequest(10L, "SUPPLIER", 10L, null, "SCHEDULED",
                null, List.of(new MetricInput("COMPLIANCE_SCORE", new BigDecimal("20"), null,
                        "VALID", null, null, null, null)), null), 99L);

        ArgumentCaptor<ScmSupplierRiskAssessment> cap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessment.class);
        verify(assessmentMapper).insert(cap.capture());
        assertEquals(500L, cap.getValue().getPreviousAssessmentId());
        assertEquals("LOW", cap.getValue().getRiskLevel());
        assertEquals(0, new BigDecimal("20.0000").compareTo(cap.getValue().getAssessmentScore()));
    }

    @Test
    void missingMetricDataIsNotTreatedAsZeroRiskAndRequiresReview()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier());
        ScmSupplierRiskRule rule = rule();
        stubRule(ruleMapper, ruleItemMapper, rule, List.of(
                ruleItem(11L, "COMPLIANCE", "COMPLIANCE_SCORE", "0.4", "SCORE", "REVIEW_REQUIRED"),
                ruleItem(12L, "QUALITY", "QUALITY_SCORE", "0.6", "SCORE", "REVIEW_REQUIRED")));
        when(triggerMapper.selectActiveRules()).thenReturn(List.of());

        AssessmentDetailVO result = service.createAssessment(new AssessmentCreateRequest(10L,
                "SUPPLIER", 10L, null, "MANUAL", null,
                List.of(new MetricInput("COMPLIANCE_SCORE", new BigDecimal("80"), null,
                        "VALID", null, null, null, null)), null), 99L);

        ArgumentCaptor<ScmSupplierRiskAssessment> aCap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessment.class);
        verify(assessmentMapper).insert(aCap.capture());
        ScmSupplierRiskAssessment assessment = aCap.getValue();
        assertEquals("REVIEW_REQUIRED", assessment.getAssessmentStatus());
        assertEquals(0, new BigDecimal("32.0000").compareTo(assessment.getAssessmentScore()));
        assertEquals("MEDIUM", assessment.getRiskLevel());
        AssessmentSnapshot snapshot = ScmSupplierRiskSnapshots.parseAssessment(
                assessment.getAssessmentSnapshot());
        assertEquals(0, new BigDecimal("40.00").compareTo(snapshot.dataCompleteness()));
        assertEquals(List.of("QUALITY_SCORE"), snapshot.missingMetricCodes());

        ArgumentCaptor<ScmSupplierRiskAssessmentItem> iCap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessmentItem.class);
        verify(itemMapper, times(2)).insert(iCap.capture());
        ScmSupplierRiskAssessmentItem missing = iCap.getAllValues().get(1);
        assertEquals("NO_DATA", missing.getDataStatus());
        assertNull(missing.getMetricScore());
        assertNull(missing.getWeightedScore());
        assertEquals("QUALITY_SCORE", result.items().get(1).metricCode());
    }

    @Test
    void allMissingMetricsNeverProduceLowRisk()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier());
        ScmSupplierRiskRule rule = rule();
        stubRule(ruleMapper, ruleItemMapper, rule, List.of(
                ruleItem(11L, "COMPLIANCE", "COMPLIANCE_SCORE", "1", "SCORE", "REVIEW_REQUIRED")));
        when(triggerMapper.selectActiveRules()).thenReturn(List.of());

        service.createAssessment(new AssessmentCreateRequest(10L, "SUPPLIER", 10L, null, "MANUAL", null,
                List.of(), null), 99L);

        ArgumentCaptor<ScmSupplierRiskAssessment> cap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessment.class);
        verify(assessmentMapper).insert(cap.capture());
        assertEquals("REVIEW_REQUIRED", cap.getValue().getAssessmentStatus());
        assertEquals("HIGH", cap.getValue().getRiskLevel());
        AssessmentSnapshot snapshot = ScmSupplierRiskSnapshots.parseAssessment(
                cap.getValue().getAssessmentSnapshot());
        assertEquals(0, BigDecimal.ZERO.compareTo(snapshot.dataCompleteness()));
        assertEquals(List.of("COMPLIANCE_SCORE"), snapshot.missingMetricCodes());
    }

    @Test
    void hardTriggerOverridesRiskLevelWithoutChangingWeightedScoreAndAutoInitiatesSuspensionReview()
    {
        when(supplierMapper.selectById(10L)).thenReturn(supplier());
        ScmSupplierRiskRule rule = rule();
        stubRule(ruleMapper, ruleItemMapper, rule, List.of(
                ruleItem(11L, "COMPLIANCE", "COMPLIANCE_SCORE", "1", "SCORE", "REVIEW_REQUIRED")));
        ScmSupplierRiskEvent event = new ScmSupplierRiskEvent();
        event.setId(70L);
        event.setSupplierId(10L);
        event.setEventType("FRAUD");
        event.setTargetType("SUPPLIER");
        event.setTargetId(10L);
        event.setEventLevel("CRITICAL");
        when(eventMapper.selectById(70L)).thenReturn(event);
        ScmSupplierRiskHardTriggerRule trigger = new ScmSupplierRiskHardTriggerRule();
        trigger.setId(5L);
        trigger.setTriggerCode("FRAUD_TRIGGER");
        trigger.setTriggerName("欺诈触发");
        trigger.setTargetType("SUPPLIER");
        trigger.setEventType("FRAUD");
        trigger.setTriggerCondition("{\"eventLevels\":[\"CRITICAL\"]}");
        trigger.setTriggeredLevel("CRITICAL");
        trigger.setActionCode("BLOCK_NEW_PURCHASE");
        trigger.setEmergencyFlag(0);
        trigger.setApprovalRequired(1);
        trigger.setRuleStatus("ACTIVE");
        trigger.setVersionNo(1);
        when(triggerMapper.selectActiveRules()).thenReturn(List.of(trigger));
        when(suspensionMapper.countOpenByScope(10L, "SUPPLIER", 10L)).thenReturn(0);

        service.createAssessment(new AssessmentCreateRequest(10L, "SUPPLIER", 10L, null, "EVENT_TRIGGERED",
                null, List.of(new MetricInput("COMPLIANCE_SCORE", new BigDecimal("35"), null, "VALID",
                        null, null, null, null)),
                List.of(new EventLinkInput(70L, "TRIGGER", new BigDecimal("10"), 1, null))), 99L);

        ArgumentCaptor<ScmSupplierRiskAssessment> aCap = ArgumentCaptor.forClass(
                ScmSupplierRiskAssessment.class);
        verify(assessmentMapper).insert(aCap.capture());
        ScmSupplierRiskAssessment assessment = aCap.getValue();
        assertEquals("CRITICAL", assessment.getRiskLevel());
        assertEquals(0, new BigDecimal("35.0000").compareTo(assessment.getAssessmentScore()));
        assertEquals(1, assessment.getHardTriggerFlag());
        assertEquals(1, assessment.getHardTriggerCount());
        assertEquals("REVIEW_REQUIRED", assessment.getAssessmentStatus());
        AssessmentSnapshot snapshot = ScmSupplierRiskSnapshots.parseAssessment(
                assessment.getAssessmentSnapshot());
        assertEquals(1, snapshot.hardTriggers().size());
        assertEquals("FRAUD_TRIGGER", snapshot.hardTriggers().get(0).triggerCode());

        ArgumentCaptor<ScmSupplierSuspension> sCap = ArgumentCaptor.forClass(ScmSupplierSuspension.class);
        verify(suspensionMapper).insert(sCap.capture());
        ScmSupplierSuspension suspension = sCap.getValue();
        assertEquals("SCM-SP-202612-000001", suspension.getSuspensionCode());
        assertEquals(10L, suspension.getSupplierId());
        assertEquals("SUPPLIER", suspension.getSuspensionScope());
        assertEquals("SUPPLIER", suspension.getTargetType());
        assertEquals(10L, suspension.getTargetId());
        assertEquals("RISK_CRITICAL", suspension.getSuspensionReasonType());
        assertEquals(assessment.getId(), suspension.getRiskAssessmentId());
        assertEquals("PENDING_APPROVAL", suspension.getSuspensionStatus());
        assertEquals(1, suspension.getApprovalRequired());
        assertEquals(99L, suspension.getCreatedBy());
        verify(suspensionMapper, never()).updateById(any(ScmSupplierSuspension.class));
        verify(historyMapper).insert(any(ScmSupplierSuspensionHistory.class));
    }

    @Test
    void confirmAssessmentFreezesConfirmationAndRejectsSecondConfirmation()
    {
        ScmSupplierRiskAssessment assessment = new ScmSupplierRiskAssessment();
        assessment.setId(800L);
        assessment.setAssessmentStatus("COMPLETED");
        when(assessmentMapper.selectByIdForUpdate(800L)).thenReturn(assessment);

        service.confirmAssessment(800L, 88L);
        assertEquals("CONFIRMED", assessment.getAssessmentStatus());
        assertEquals(88L, assessment.getConfirmedBy());
        assertNotNull(assessment.getConfirmedAt());
        verify(assessmentMapper).updateById(assessment);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.confirmAssessment(800L, 88L));
        assertEquals("当前风险评估状态不允许确认", ex.getMessage());
    }
}
