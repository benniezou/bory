package com.bory.scm.supplier.improvement.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementAction;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementPlan;
import com.bory.scm.supplier.improvement.domain.ScmSupplierImprovementVerification;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.ActionCreateRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.ActionSubmitRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.PlanCreateRequest;
import com.bory.scm.supplier.improvement.dto.ScmSupplierImprovementDtos.VerificationCreateRequest;
import com.bory.scm.supplier.improvement.mapper.ScmSupplierImprovementActionMapper;
import com.bory.scm.supplier.improvement.mapper.ScmSupplierImprovementPlanMapper;
import com.bory.scm.supplier.improvement.mapper.ScmSupplierImprovementVerificationMapper;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.ActionVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.PlanDetailVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.PlanVO;
import com.bory.scm.supplier.improvement.vo.ScmSupplierImprovementVOs.VerificationVO;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierContact;
import com.bory.scm.supplier.master.mapper.ScmSupplierContactMapper;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.performance.domain.ScmSupplierPerformanceAssessment;
import com.bory.scm.supplier.performance.mapper.ScmSupplierPerformanceAssessmentMapper;
import com.bory.scm.supplier.risk.mapper.ScmSupplierRiskEventMapper;

class ScmSupplierImprovementServiceImplTest
{
    private ScmSupplierImprovementPlanMapper planMapper;
    private ScmSupplierImprovementActionMapper actionMapper;
    private ScmSupplierImprovementVerificationMapper verificationMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmSupplierContactMapper contactMapper;
    private ScmSupplierPerformanceAssessmentMapper assessmentMapper;
    private ScmSupplierRiskEventMapper riskEventMapper;
    private ScmNumberService numberService;
    private ScmSupplierImprovementServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierImprovementPlan.class);
        initTableInfo(ScmSupplierImprovementAction.class);
        initTableInfo(ScmSupplierImprovementVerification.class);
        planMapper = mock(ScmSupplierImprovementPlanMapper.class);
        actionMapper = mock(ScmSupplierImprovementActionMapper.class);
        verificationMapper = mock(ScmSupplierImprovementVerificationMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        contactMapper = mock(ScmSupplierContactMapper.class);
        assessmentMapper = mock(ScmSupplierPerformanceAssessmentMapper.class);
        riskEventMapper = mock(ScmSupplierRiskEventMapper.class);
        numberService = mock(ScmNumberService.class);
        when(planMapper.insert(any(ScmSupplierImprovementPlan.class))).thenReturn(1);
        when(planMapper.updateById(any(ScmSupplierImprovementPlan.class))).thenReturn(1);
        when(actionMapper.insert(any(ScmSupplierImprovementAction.class))).thenReturn(1);
        when(actionMapper.updateById(any(ScmSupplierImprovementAction.class))).thenReturn(1);
        when(verificationMapper.insert(any(ScmSupplierImprovementVerification.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_IMPROVEMENT_PLAN"), anyLong()))
                .thenReturn("SCM-IP-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_IMPROVEMENT_VERIFICATION"), anyLong()))
                .thenReturn("SCM-IV-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierImprovementServiceImpl(planMapper, actionMapper, verificationMapper,
                supplierMapper, contactMapper, assessmentMapper, riskEventMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static ScmSupplierImprovementPlan plan(Long id, String status)
    {
        ScmSupplierImprovementPlan plan = new ScmSupplierImprovementPlan();
        plan.setId(id);
        plan.setPlanCode("SCM-IP-1");
        plan.setSupplierId(10L);
        plan.setPlanName("质量整改");
        plan.setImprovementType("QUALITY");
        plan.setSourceType("MANUAL");
        plan.setPriority("HIGH");
        plan.setPlanStatus(status);
        plan.setPlanDescription("整改");
        plan.setInternalOwnerId(9L);
        plan.setPlannedFinishAt(LocalDateTime.of(2026, 12, 30, 0, 0));
        plan.setCreatedBy(1L);
        plan.setCreatedAt(LocalDateTime.now());
        return plan;
    }

    private static ScmSupplierImprovementAction action(Long id, Long planId, String status)
    {
        ScmSupplierImprovementAction action = new ScmSupplierImprovementAction();
        action.setId(id);
        action.setPlanId(planId);
        action.setActionNo(1);
        action.setActionTitle("整改行动");
        action.setActionDescription("说明");
        action.setResponsibleType("INTERNAL");
        action.setResponsibleId("9");
        action.setActionStatus(status);
        action.setPlannedFinishAt(LocalDateTime.of(2026, 12, 28, 0, 0));
        action.setCreatedAt(LocalDateTime.now());
        return action;
    }

    @Test
    void createPlanValidatesSourceSupplierAndPreventsDuplicateActivePlan()
    {
        ScmSupplierPerformanceAssessment assessment = new ScmSupplierPerformanceAssessment();
        assessment.setId(80L);
        assessment.setSupplierId(10L);
        when(assessmentMapper.selectById(80L)).thenReturn(assessment);
        when(planMapper.countActiveBySource(10L, "PERFORMANCE_ASSESSMENT", 80L, "QUALITY")).thenReturn(0);
        LocalDateTime start = LocalDateTime.of(2026, 12, 23, 9, 0);
        PlanCreateRequest request = new PlanCreateRequest(10L, "质量整改计划", "QUALITY",
                "PERFORMANCE_ASSESSMENT", 80L, "SCM-PA-1", "HIGH", "针对质量得分偏低整改",
                "合格率>98%", null, 9L, start, start.plusDays(7));

        PlanDetailVO result = service.createPlan(request, 9L);

        ArgumentCaptor<ScmSupplierImprovementPlan> cap = ArgumentCaptor.forClass(
                ScmSupplierImprovementPlan.class);
        verify(planMapper).insert(cap.capture());
        ScmSupplierImprovementPlan plan = cap.getValue();
        assertNotNull(plan.getId());
        assertEquals("SCM-IP-202612-000001", plan.getPlanCode());
        assertEquals("IN_PROGRESS", plan.getPlanStatus());
        assertEquals(10L, plan.getSupplierId());
        assertEquals("QUALITY", plan.getImprovementType());
        assertEquals("PERFORMANCE_ASSESSMENT", plan.getSourceType());
        assertEquals(80L, plan.getSourceId());
        assertEquals("SCM-PA-1", plan.getSourceReferenceNo());
        assertEquals(9L, plan.getCreatedBy());
        assertNotNull(plan.getCreatedAt());
        assertNull(plan.getUpdatedAt());
        assertNull(plan.getActualFinishAt());
        assertEquals("IN_PROGRESS", result.plan().planStatus());

        when(planMapper.countActiveBySource(10L, "PERFORMANCE_ASSESSMENT", 80L, "QUALITY")).thenReturn(1);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.createPlan(request, 9L));
        assertEquals("同一来源同一改善类型已存在未关闭的改善计划", duplicate.getMessage());

        PlanCreateRequest wrongSource = new PlanCreateRequest(10L, "质量问题整改", "QUALITY",
                "PERFORMANCE_ASSESSMENT", 81L, null, "HIGH", "说明", null, null, 9L, start,
                start.plusDays(7));
        when(assessmentMapper.selectById(81L)).thenReturn(null);
        ServiceException missingSource = assertThrows(ServiceException.class,
                () -> service.createPlan(wrongSource, 9L));
        assertEquals("改善计划来源记录不存在", missingSource.getMessage());

        PlanCreateRequest badType = new PlanCreateRequest(10L, "非法来源", "QUALITY", "UNKNOWN", null,
                null, "HIGH", "说明", null, null, 9L, start, start.plusDays(7));
        ServiceException typeError = assertThrows(ServiceException.class,
                () -> service.createPlan(badType, 9L));
        assertEquals("改善计划来源类型取值不合法：UNKNOWN", typeError.getMessage());
    }

    @Test
    void addActionValidatesResponsibleIdentityAndSubmitMovesPlanToPendingVerification()
    {
        ScmSupplierImprovementPlan plan = plan(50L, "IN_PROGRESS");
        when(planMapper.selectByIdForUpdate(50L)).thenReturn(plan);
        when(actionMapper.selectMaxActionNo(50L)).thenReturn(1);
        LocalDateTime start = LocalDateTime.of(2026, 12, 23, 9, 0);

        ActionVO added = service.addAction(50L, new ActionCreateRequest("返工复检", "对不合格批次返工",
                "INTERNAL", "9", start, start.plusDays(2)), 9L);

        ArgumentCaptor<ScmSupplierImprovementAction> actionCap = ArgumentCaptor.forClass(
                ScmSupplierImprovementAction.class);
        verify(actionMapper).insert(actionCap.capture());
        ScmSupplierImprovementAction createAction = actionCap.getValue();
        assertEquals(2, createAction.getActionNo());
        assertEquals("PENDING", createAction.getActionStatus());
        assertEquals("INTERNAL", createAction.getResponsibleType());
        assertEquals("9", createAction.getResponsibleId());
        assertNotNull(createAction.getCreatedAt());
        assertEquals("PENDING", added.actionStatus());

        ServiceException internalInvalid = assertThrows(ServiceException.class,
                () -> service.addAction(50L, new ActionCreateRequest("行动", "说明", "INTERNAL",
                        "SUP-1", start, start.plusDays(2)), 9L));
        assertEquals("内部责任人必须是内部员工ID", internalInvalid.getMessage());

        ScmSupplierContact contact = new ScmSupplierContact();
        contact.setId(300L);
        contact.setSupplierId(10L);
        contact.setIsActive(1);
        when(contactMapper.selectById(300L)).thenReturn(contact);
        service.addAction(50L, new ActionCreateRequest("供应商行动", "说明", "SUPPLIER", "300",
                start, start.plusDays(2)), 9L);
        ScmSupplierContact otherContact = new ScmSupplierContact();
        otherContact.setId(301L);
        otherContact.setSupplierId(99L);
        otherContact.setIsActive(1);
        when(contactMapper.selectById(301L)).thenReturn(otherContact);
        ServiceException supplierInvalid = assertThrows(ServiceException.class,
                () -> service.addAction(50L, new ActionCreateRequest("供应商行动", "说明", "SUPPLIER",
                        "301", start, start.plusDays(2)), 9L));
        assertEquals("供应商责任人必须是该供应商有效联系人", supplierInvalid.getMessage());

        service.addAction(50L, new ActionCreateRequest("第三方行动", "说明", "THIRD_PARTY",
                "第三方检测机构A", start, start.plusDays(2)), 9L);

        ScmSupplierImprovementAction pending = action(70L, 50L, "PENDING");
        when(actionMapper.selectByIdForUpdate(70L)).thenReturn(pending);
        when(planMapper.selectByIdForUpdate(50L)).thenReturn(plan);
        ActionVO submitted = service.submitAction(50L, 70L,
                new ActionSubmitRequest("已完成返工并提交报告", 901L), 9L);
        assertEquals("SUBMITTED", pending.getActionStatus());
        assertEquals("已完成返工并提交报告", pending.getCompletionResult());
        assertEquals(901L, pending.getEvidenceFileId());
        assertNotNull(pending.getSubmittedAt());
        assertNotNull(pending.getUpdatedAt());
        assertEquals("PENDING_VERIFICATION", plan.getPlanStatus());
        verify(actionMapper).updateById(pending);
        verify(planMapper).updateById(plan);
        assertEquals("SUBMITTED", submitted.actionStatus());
    }

    @Test
    void verificationFailureAddsNewRoundWithoutOverwriteAndPassCompletesPlan()
    {
        ScmSupplierImprovementPlan plan = plan(50L, "PENDING_VERIFICATION");
        ScmSupplierImprovementAction action = action(70L, 50L, "SUBMITTED");
        when(planMapper.selectByIdForUpdate(50L)).thenReturn(plan);
        when(actionMapper.selectById(70L)).thenReturn(action);
        when(verificationMapper.selectMaxRoundByAction(50L, 70L)).thenReturn(null);
        LocalDateTime next = LocalDateTime.of(2026, 12, 26, 9, 0);

        VerificationVO failed = service.addVerification(50L, new VerificationCreateRequest(70L, "ON_SITE",
                "FAIL", "现场仍发现不合格", null, next), 9L);

        ArgumentCaptor<ScmSupplierImprovementVerification> failCap = ArgumentCaptor.forClass(
                ScmSupplierImprovementVerification.class);
        verify(verificationMapper).insert(failCap.capture());
        ScmSupplierImprovementVerification failVerification = failCap.getValue();
        assertEquals("SCM-IV-202612-000001", failVerification.getVerificationCode());
        assertEquals(1, failVerification.getVerificationRound());
        assertEquals("ON_SITE", failVerification.getVerificationType());
        assertEquals("FAIL", failVerification.getVerificationResult());
        assertEquals(9L, failVerification.getVerifierId());
        assertNotNull(failVerification.getVerifiedAt());
        assertEquals(next, failVerification.getNextVerificationAt());
        assertEquals("REWORK_REQUIRED", action.getActionStatus());
        assertEquals("IN_PROGRESS", plan.getPlanStatus());
        verify(actionMapper).updateById(action);
        verify(planMapper).updateById(plan);
        assertEquals("FAIL", failed.verificationResult());

        action.setActionStatus("SUBMITTED");
        plan.setPlanStatus("PENDING_VERIFICATION");
        when(actionMapper.selectByIdForUpdate(70L)).thenReturn(action);
        when(actionMapper.selectById(70L)).thenReturn(action);
        when(verificationMapper.selectMaxRoundByAction(50L, 70L)).thenReturn(1);
        when(actionMapper.selectByPlanId(50L)).thenReturn(List.of(action));
        when(verificationMapper.selectByPlanId(50L)).thenReturn(List.of(failVerification));

        VerificationVO passed = service.addVerification(50L, new VerificationCreateRequest(70L,
                "QUALITY_RESULT", "PASS", "复检合格", 902L, null), 9L);

        ArgumentCaptor<ScmSupplierImprovementVerification> passCap = ArgumentCaptor.forClass(
                ScmSupplierImprovementVerification.class);
        verify(verificationMapper, org.mockito.Mockito.times(2)).insert(passCap.capture());
        ScmSupplierImprovementVerification passVerification = passCap.getAllValues().get(1);
        assertEquals(2, passVerification.getVerificationRound());
        assertEquals("PASS", passVerification.getVerificationResult());
        assertEquals("COMPLETED", action.getActionStatus());
        assertNotNull(action.getActualFinishAt());
        assertEquals("COMPLETED", plan.getPlanStatus());
        assertNotNull(plan.getActualFinishAt());
        assertEquals(1, failVerification.getVerificationRound());
        assertEquals("PASS", passed.verificationResult());
    }

    @Test
    void closePlanRequiresCompletedActionsAndPassedVerification()
    {
        ScmSupplierImprovementPlan plan = plan(50L, "COMPLETED");
        ScmSupplierImprovementAction completed = action(70L, 50L, "COMPLETED");
        ScmSupplierImprovementVerification pass = new ScmSupplierImprovementVerification();
        pass.setVerificationResult("PASS");
        when(planMapper.selectByIdForUpdate(50L)).thenReturn(plan);
        when(actionMapper.selectByPlanId(50L)).thenReturn(List.of(completed));
        when(verificationMapper.selectByPlanId(50L)).thenReturn(List.of(pass));

        PlanVO closed = service.closePlan(50L, 9L);

        assertEquals("CLOSED", plan.getPlanStatus());
        assertNotNull(plan.getUpdatedAt());
        verify(planMapper).updateById(plan);
        assertEquals("CLOSED", closed.planStatus());

        ScmSupplierImprovementAction pending = action(71L, 50L, "PENDING");
        when(actionMapper.selectByPlanId(50L)).thenReturn(List.of(pending));
        ServiceException actionError = assertThrows(ServiceException.class,
                () -> service.closePlan(50L, 9L));
        assertEquals("仍有未完成的改善行动，不能关闭改善计划", actionError.getMessage());

        when(actionMapper.selectByPlanId(50L)).thenReturn(List.of(completed));
        when(verificationMapper.selectByPlanId(50L)).thenReturn(List.of());
        ServiceException verifyError = assertThrows(ServiceException.class,
                () -> service.closePlan(50L, 9L));
        assertEquals("缺少通过的改善验证记录，不能关闭改善计划", verifyError.getMessage());

        ScmSupplierImprovementPlan cancelled = plan(51L, "IN_PROGRESS");
        when(planMapper.selectByIdForUpdate(51L)).thenReturn(cancelled);
        PlanVO cancel = service.cancelPlan(51L, 9L);
        assertEquals("CANCELLED", cancelled.getPlanStatus());
        assertEquals("CANCELLED", cancel.planStatus());
        ServiceException closeCancelled = assertThrows(ServiceException.class,
                () -> service.closePlan(51L, 9L));
        assertEquals("改善计划已关闭或取消，不能重复关闭", closeCancelled.getMessage());
    }
}
