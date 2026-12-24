package com.bory.scm.supplier.governance.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.governance.domain.ScmDataRetentionPolicy;
import com.bory.scm.supplier.governance.domain.ScmDataScopeAssignment;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRule;
import com.bory.scm.supplier.governance.domain.ScmDataScopeRuleItem;
import com.bory.scm.supplier.governance.domain.ScmReconciliationDetail;
import com.bory.scm.supplier.governance.domain.ScmReconciliationTask;
import com.bory.scm.supplier.governance.domain.ScmStateTransitionLog;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeAssignmentCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.DataScopeRuleItemInput;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationDetailInput;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationExecutionRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationResolutionRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.ReconciliationTaskCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.RetentionPolicyCreateRequest;
import com.bory.scm.supplier.governance.dto.ScmDataGovernanceDtos.StateTransitionRequest;
import com.bory.scm.supplier.governance.mapper.ScmDataRetentionPolicyMapper;
import com.bory.scm.supplier.governance.mapper.ScmDataScopeAssignmentMapper;
import com.bory.scm.supplier.governance.mapper.ScmDataScopeRuleItemMapper;
import com.bory.scm.supplier.governance.mapper.ScmDataScopeRuleMapper;
import com.bory.scm.supplier.governance.mapper.ScmReconciliationDetailMapper;
import com.bory.scm.supplier.governance.mapper.ScmReconciliationTaskMapper;
import com.bory.scm.supplier.governance.mapper.ScmStateTransitionLogMapper;
import com.bory.scm.supplier.governance.service.IScmDataGovernanceService;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeAssignmentVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.DataScopeRuleVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationDetailVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationExecutionVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.ReconciliationTaskVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.RetentionPolicyVO;
import com.bory.scm.supplier.governance.vo.ScmDataGovernanceVOs.StateTransitionLogVO;
import com.bory.scm.supplier.master.support.ScmNumberService;

class ScmDataGovernanceServiceImplTest
{
    private ScmDataScopeRuleMapper ruleMapper;
    private ScmDataScopeRuleItemMapper ruleItemMapper;
    private ScmDataScopeAssignmentMapper assignmentMapper;
    private ScmReconciliationTaskMapper taskMapper;
    private ScmReconciliationDetailMapper detailMapper;
    private ScmStateTransitionLogMapper logMapper;
    private ScmDataRetentionPolicyMapper retentionMapper;
    private ScmNumberService numberService;
    private IScmDataGovernanceService service;

    @BeforeEach
    void setUp() throws Exception
    {
        ruleMapper = mock(ScmDataScopeRuleMapper.class);
        ruleItemMapper = mock(ScmDataScopeRuleItemMapper.class);
        assignmentMapper = mock(ScmDataScopeAssignmentMapper.class);
        taskMapper = mock(ScmReconciliationTaskMapper.class);
        detailMapper = mock(ScmReconciliationDetailMapper.class);
        logMapper = mock(ScmStateTransitionLogMapper.class);
        retentionMapper = mock(ScmDataRetentionPolicyMapper.class);
        numberService = mock(ScmNumberService.class);
        when(ruleMapper.insert(any(ScmDataScopeRule.class))).thenReturn(1);
        when(ruleItemMapper.insert(any(ScmDataScopeRuleItem.class))).thenReturn(1);
        when(assignmentMapper.insert(any(ScmDataScopeAssignment.class))).thenReturn(1);
        when(assignmentMapper.updateById(any(ScmDataScopeAssignment.class))).thenReturn(1);
        when(taskMapper.insert(any(ScmReconciliationTask.class))).thenReturn(1);
        when(taskMapper.updateById(any(ScmReconciliationTask.class))).thenReturn(1);
        when(detailMapper.insert(any(ScmReconciliationDetail.class))).thenReturn(1);
        when(detailMapper.updateById(any(ScmReconciliationDetail.class))).thenReturn(1);
        when(logMapper.insert(any(ScmStateTransitionLog.class))).thenReturn(1);
        when(retentionMapper.insert(any(ScmDataRetentionPolicy.class))).thenReturn(1);
        Class<?> impl = Class.forName(
                "com.bory.scm.supplier.governance.service.impl.ScmDataGovernanceServiceImpl");
        service = (IScmDataGovernanceService) impl
                .getConstructor(ScmDataScopeRuleMapper.class, ScmDataScopeRuleItemMapper.class,
                        ScmDataScopeAssignmentMapper.class, ScmReconciliationTaskMapper.class,
                        ScmReconciliationDetailMapper.class, ScmStateTransitionLogMapper.class,
                        ScmDataRetentionPolicyMapper.class, ScmNumberService.class)
                .newInstance(ruleMapper, ruleItemMapper, assignmentMapper, taskMapper,
                        detailMapper, logMapper, retentionMapper, numberService);
    }

    private static ScmDataScopeRule scopeRule(Long id, String businessDomain, String scopeMode,
            String status)
    {
        ScmDataScopeRule rule = new ScmDataScopeRule();
        rule.setId(id);
        rule.setRuleCode("SCOPE_" + id);
        rule.setRuleName("数据范围规则");
        rule.setBusinessDomain(businessDomain);
        rule.setResourceType("PURCHASE_ORDER");
        rule.setScopeMode(scopeMode);
        rule.setRuleStatus(status);
        rule.setRuleVersion(1);
        rule.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        rule.setCreatedBy(1L);
        rule.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return rule;
    }

    private static ScmDataScopeAssignment assignment(Long id, Long ruleId, String principalType,
            String principalId, String status)
    {
        ScmDataScopeAssignment assignment = new ScmDataScopeAssignment();
        assignment.setId(id);
        assignment.setRuleId(ruleId);
        assignment.setPrincipalType(principalType);
        assignment.setPrincipalId(principalId);
        assignment.setAssignmentStatus(status);
        assignment.setEffectiveAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        assignment.setAssignedBy(1L);
        assignment.setAssignedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return assignment;
    }

    private static ScmReconciliationTask task(Long id, String sourceSystem, String targetSystem)
    {
        ScmReconciliationTask task = new ScmReconciliationTask();
        task.setId(id);
        task.setTaskCode("SCM-RC-202612-000001");
        task.setTaskName("采购订单对账");
        task.setReconciliationType("PURCHASE_ORDER");
        task.setSourceSystem(sourceSystem);
        task.setTargetSystem(targetSystem);
        task.setBusinessDomain("SUPPLIER_ORDER");
        task.setExecutionMode("MANUAL");
        task.setComparisonRule("{\"fields\":[\"orderStatus\"]}");
        task.setRuleVersion(1);
        task.setTaskStatus("ACTIVE");
        task.setCreatedBy(3L);
        task.setCreatedAt(LocalDateTime.of(2026, 12, 1, 0, 0));
        return task;
    }

    private static ScmReconciliationDetail detail(Long id, String processingStatus)
    {
        ScmReconciliationDetail detail = new ScmReconciliationDetail();
        detail.setId(id);
        detail.setTaskId(800L);
        detail.setExecutionNo(1);
        detail.setDetailKey("PO:" + id);
        detail.setBusinessType("PURCHASE_ORDER");
        detail.setBusinessId(String.valueOf(id));
        detail.setSourceSystem("PUR");
        detail.setSourceReferenceId("PUR-" + id);
        detail.setTargetSystem("SCM");
        detail.setTargetReferenceId("SCM-" + id);
        detail.setComparisonStatus("DATA_DIFFERENT");
        detail.setProcessingStatus(processingStatus);
        detail.setCreatedAt(LocalDateTime.of(2026, 12, 1, 0, 0));
        return detail;
    }

    @Test
    void createDataScopeRuleVersionsAndEnforcesItemPriority()
    {
        when(ruleMapper.selectMaxVersionByCode("SCOPE_A")).thenReturn(2);
        AtomicReference<ScmDataScopeRule> savedRule = new AtomicReference<>();
        when(ruleMapper.insert(any(ScmDataScopeRule.class))).thenAnswer(inv -> {
            savedRule.set(inv.getArgument(0));
            return 1;
        });
        AtomicReference<List<ScmDataScopeRuleItem>> savedItems =
                new AtomicReference<>(new ArrayList<>());
        when(ruleItemMapper.insert(any(ScmDataScopeRuleItem.class))).thenAnswer(inv -> {
            savedItems.get().add(inv.getArgument(0));
            return 1;
        });
        LocalDateTime effectiveAt = LocalDateTime.of(2026, 12, 1, 0, 0);
        DataScopeRuleVO created = service.createDataScopeRule(new DataScopeRuleCreateRequest(
                "SCOPE_A", "采购订单数据范围", "SUPPLIER_ORDER", "PURCHASE_ORDER", "ASSIGNED",
                effectiveAt, null, "按供应商隔离", List.of(
                        new DataScopeRuleItemInput("SUPPLIER", "100", "INCLUDE", 10),
                        new DataScopeRuleItemInput("SUPPLIER", "100", "EXCLUDE", 1))), 1L);
        assertEquals(3, created.ruleVersion());
        assertEquals("ACTIVE", created.ruleStatus());
        assertEquals(2, created.items().size());
        assertEquals(3, savedRule.get().getRuleVersion());
        assertEquals(2, savedItems.get().size());
        ScmDataScopeRuleItem exclude = savedItems.get().stream()
                .filter(item -> "EXCLUDE".equals(item.getIncludeExclude())).findFirst()
                .orElseThrow();
        assertEquals(1, exclude.getPriority());

        ServiceException conflictPriority = assertThrows(ServiceException.class,
                () -> service.createDataScopeRule(new DataScopeRuleCreateRequest("SCOPE_A",
                        "冲突优先级", "SUPPLIER_ORDER", "PURCHASE_ORDER", "ASSIGNED",
                        effectiveAt, null, null, List.of(
                                new DataScopeRuleItemInput("SUPPLIER", "100", "INCLUDE", 1),
                                new DataScopeRuleItemInput("SUPPLIER", "100", "EXCLUDE", 10))),
                        1L));
        assertEquals("排除范围优先级必须高于包含范围", conflictPriority.getMessage());
        ServiceException duplicateItem = assertThrows(ServiceException.class,
                () -> service.createDataScopeRule(new DataScopeRuleCreateRequest("SCOPE_A",
                        "重复明细", "SUPPLIER_ORDER", "PURCHASE_ORDER", "ASSIGNED",
                        effectiveAt, null, null, List.of(
                                new DataScopeRuleItemInput("SUPPLIER", "100", "INCLUDE", 5),
                                new DataScopeRuleItemInput("SUPPLIER", "100", "INCLUDE", 6))),
                        1L));
        assertEquals("数据范围规则明细不能重复", duplicateItem.getMessage());
        verify(ruleMapper, times(1)).insert(any(ScmDataScopeRule.class));
        verify(ruleItemMapper, times(2)).insert(any(ScmDataScopeRuleItem.class));
    }

    @Test
    void assignDataScopeRejectsDuplicateAndMisusedPortalIdentity()
    {
        ScmDataScopeRule normalRule = scopeRule(501L, "SUPPLIER_ORDER", "ASSIGNED", "ACTIVE");
        when(ruleMapper.selectById(501L)).thenReturn(normalRule);
        LocalDateTime effectiveAt = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime expireAt = LocalDateTime.of(2027, 1, 1, 0, 0);
        LocalDateTime assignedAt = LocalDateTime.of(2026, 12, 1, 9, 0);
        when(assignmentMapper.selectActiveByPrincipalAndRule("USER", "U001", 501L))
                .thenReturn(assignment(701L, 501L, "USER", "U001", "ACTIVE"));
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.assignDataScope(new DataScopeAssignmentCreateRequest(501L, "USER",
                        "U001", effectiveAt, expireAt, "采购员"), 9L, assignedAt));
        assertEquals("该主体已存在生效的数据范围授权", duplicate.getMessage());
        verify(assignmentMapper, never()).insert(any(ScmDataScopeAssignment.class));

        when(assignmentMapper.selectActiveByPrincipalAndRule("USER", "U002", 501L))
                .thenReturn(null);
        AtomicReference<ScmDataScopeAssignment> saved = new AtomicReference<>();
        when(assignmentMapper.insert(any(ScmDataScopeAssignment.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });
        DataScopeAssignmentVO assigned = service.assignDataScope(
                new DataScopeAssignmentCreateRequest(501L, "USER", "U002", effectiveAt, expireAt,
                        "采购员"), 9L, assignedAt);
        assertEquals("ACTIVE", assigned.assignmentStatus());
        assertEquals(9L, assigned.assignedBy());
        assertEquals(assignedAt, assigned.assignedAt());
        assertNotNull(saved.get().getId());

        ScmDataScopeRule masterRule = scopeRule(502L, "SUPPLIER_MASTER", "ASSIGNED", "ACTIVE");
        when(ruleMapper.selectById(502L)).thenReturn(masterRule);
        ServiceException portal = assertThrows(ServiceException.class,
                () -> service.assignDataScope(new DataScopeAssignmentCreateRequest(502L,
                        "PORTAL_IDENTITY", "EXT-1", effectiveAt, expireAt, null), 9L, assignedAt));
        assertEquals("门户身份数据范围仅适用于供应商门户业务域", portal.getMessage());
        verify(assignmentMapper, times(1)).insert(any(ScmDataScopeAssignment.class));
    }

    @Test
    void revokeDataScopeAssignmentKeepsHistoryRow()
    {
        ScmDataScopeAssignment active = assignment(601L, 501L, "USER", "U002", "ACTIVE");
        when(assignmentMapper.selectByIdForUpdate(601L)).thenReturn(active);
        LocalDateTime revokedAt = LocalDateTime.of(2026, 12, 2, 9, 0);
        DataScopeAssignmentVO revoked = service.revokeDataScopeAssignment(601L, 7L, revokedAt);
        assertEquals("REVOKED", revoked.assignmentStatus());
        assertEquals(7L, revoked.revokedBy());
        assertEquals(revokedAt, revoked.revokedAt());
        assertEquals("USER", active.getPrincipalType());
        verify(assignmentMapper).updateById(active);
        verify(assignmentMapper, never()).deleteById(601L);
        ServiceException second = assertThrows(ServiceException.class,
                () -> service.revokeDataScopeAssignment(601L, 7L, revokedAt.plusMinutes(1)));
        assertEquals("仅生效中的授权可以撤销", second.getMessage());
    }

    @Test
    void reconciliationTaskGeneratesCodeAndExecutionKeepsRounds()
    {
        when(numberService.next(eq("SCM_RECONCILIATION_TASK"), anyLong()))
                .thenReturn("SCM-RC-202612-000001");
        ReconciliationTaskVO task = service.createReconciliationTask(
                new ReconciliationTaskCreateRequest("采购订单对账", "PURCHASE_ORDER", "PUR",
                        "SCM", "SUPPLIER_ORDER", "MANUAL", null,
                        "{\"fields\":[\"orderStatus\"]}", 1, null), 3L);
        assertEquals("SCM-RC-202612-000001", task.taskCode());
        assertEquals("ACTIVE", task.taskStatus());
        assertEquals(3L, task.createdBy());
        verify(taskMapper).insert(any(ScmReconciliationTask.class));
        verify(numberService).next(eq("SCM_RECONCILIATION_TASK"), anyLong());

        ServiceException scheduled = assertThrows(ServiceException.class,
                () -> service.createReconciliationTask(new ReconciliationTaskCreateRequest("定时对账",
                        "PURCHASE_ORDER", "PUR", "SCM", "SUPPLIER_ORDER", "SCHEDULED", null,
                        "{}", 1, null), 3L));
        assertEquals("定时对账必须配置调度表达式", scheduled.getMessage());
        ServiceException sameSystem = assertThrows(ServiceException.class,
                () -> service.createReconciliationTask(new ReconciliationTaskCreateRequest("同系统对账",
                        "PURCHASE_ORDER", "PUR", "PUR", "SUPPLIER_ORDER", "MANUAL", null,
                        "{}", 1, null), 3L));
        assertEquals("来源系统与目标系统不能相同", sameSystem.getMessage());
        verify(taskMapper, times(1)).insert(any(ScmReconciliationTask.class));

        ScmReconciliationTask storedTask = task(800L, "PUR", "SCM");
        when(taskMapper.selectByIdForUpdate(800L)).thenReturn(storedTask);
        when(detailMapper.selectMaxExecutionNo(800L)).thenReturn(0, 1);
        List<ReconciliationDetailInput> details = List.of(
                new ReconciliationDetailInput("PO:1", "PURCHASE_ORDER", "1", "PUR-1", "SCM-1",
                        "MATCH", "a".repeat(64), "a".repeat(64), null),
                new ReconciliationDetailInput("PO:2", "PURCHASE_ORDER", "2", "PUR-2", null,
                        "DATA_DIFFERENT", "b".repeat(64), null, "{\"field\":\"qty\"}"));
        LocalDateTime executedAt = LocalDateTime.of(2026, 12, 5, 10, 0);
        ReconciliationExecutionVO first = service.submitReconciliationExecution(800L,
                new ReconciliationExecutionRequest(details), executedAt);
        assertEquals(1, first.executionNo());
        assertEquals(2, first.totalCount());
        assertEquals(1, first.discrepancyCount());
        assertEquals("NONE", first.details().get(0).processingStatus());
        assertEquals("OPEN", first.details().get(1).processingStatus());
        assertEquals("PUR", first.details().get(0).sourceSystem());
        assertEquals("SCM", first.details().get(0).targetSystem());
        assertEquals(executedAt, storedTask.getLastExecutionAt());
        verify(taskMapper).updateById(storedTask);

        ReconciliationExecutionVO second = service.submitReconciliationExecution(800L,
                new ReconciliationExecutionRequest(details), executedAt.plusHours(1));
        assertEquals(2, second.executionNo());
        assertEquals(1, second.discrepancyCount());
        ArgumentCaptor<ScmReconciliationDetail> captor =
                ArgumentCaptor.forClass(ScmReconciliationDetail.class);
        verify(detailMapper, times(4)).insert(captor.capture());
        List<ScmReconciliationDetail> inserted = captor.getAllValues();
        assertEquals(1, inserted.get(0).getExecutionNo());
        assertEquals(1, inserted.get(1).getExecutionNo());
        assertEquals("PO:1", inserted.get(0).getDetailKey());
        assertEquals(2, inserted.get(2).getExecutionNo());
        assertEquals(2, inserted.get(3).getExecutionNo());
        assertEquals("OPEN", inserted.get(3).getProcessingStatus());
    }

    @Test
    void resolveReconciliationDetailProposesResolutionWithoutAuthorityMutation()
    {
        ScmReconciliationDetail open = detail(900L, "OPEN");
        when(detailMapper.selectByIdForUpdate(900L)).thenReturn(open);
        LocalDateTime resolvedAt = LocalDateTime.of(2026, 12, 6, 9, 0);
        ReconciliationDetailVO resolved = service.resolveReconciliationDetail(900L,
                new ReconciliationResolutionRequest("SOURCE_CORRECTION", "回权威来源修正数量"),
                77L, resolvedAt);
        assertEquals("RESOLVED", resolved.processingStatus());
        assertEquals("SOURCE_CORRECTION", resolved.resolutionType());
        assertEquals("回权威来源修正数量", resolved.resolutionRemark());
        assertEquals(77L, resolved.resolvedBy());
        assertEquals(resolvedAt, resolved.resolvedAt());
        verify(detailMapper).updateById(open);
        verifyNoInteractions(ruleMapper, ruleItemMapper, assignmentMapper, taskMapper, logMapper,
                retentionMapper, numberService);

        ServiceException done = assertThrows(ServiceException.class,
                () -> service.resolveReconciliationDetail(900L,
                        new ReconciliationResolutionRequest("MANUAL_CONFIRM", "再次处理"), 77L,
                        resolvedAt.plusMinutes(1)));
        assertEquals("对账明细已处理，不能重复处理", done.getMessage());

        ScmReconciliationDetail ignoreDetail = detail(901L, "OPEN");
        when(detailMapper.selectByIdForUpdate(901L)).thenReturn(ignoreDetail);
        ServiceException reasonRequired = assertThrows(ServiceException.class,
                () -> service.resolveReconciliationDetail(901L,
                        new ReconciliationResolutionRequest("IGNORE_WITH_REASON", null), 77L,
                        resolvedAt));
        assertEquals("忽略差异必须填写处理说明", reasonRequired.getMessage());
        ReconciliationDetailVO ignored = service.resolveReconciliationDetail(901L,
                new ReconciliationResolutionRequest("IGNORE_WITH_REASON", "重复记录"), 77L,
                resolvedAt);
        assertEquals("IGNORED", ignored.processingStatus());
        assertEquals("IGNORE_WITH_REASON", ignored.resolutionType());
    }

    @Test
    void appendStateTransitionComputesNextSequence()
    {
        when(logMapper.selectMaxTransitionNo("SUPPLIER", 11L)).thenReturn(2);
        AtomicReference<ScmStateTransitionLog> saved = new AtomicReference<>();
        when(logMapper.insert(any(ScmStateTransitionLog.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });
        LocalDateTime occurredAt = LocalDateTime.of(2026, 12, 7, 8, 0);
        StateTransitionLogVO vo = service.appendStateTransition(new StateTransitionRequest(
                "SUPPLIER", 11L, "DRAFT", "SUBMITTED", "SUBMIT_ADMISSION", "INTERNAL", "5",
                "提交准入", null, null, occurredAt));
        assertEquals(3, vo.transitionNo());
        assertEquals("DRAFT", vo.previousStatus());
        assertEquals("SUBMITTED", vo.newStatus());
        assertEquals(occurredAt, vo.occurredAt());
        assertNotNull(saved.get().getCreatedAt());
        verify(logMapper).insert(any(ScmStateTransitionLog.class));
        ServiceException invalidOperator = assertThrows(ServiceException.class,
                () -> service.appendStateTransition(new StateTransitionRequest("SUPPLIER", 11L,
                        "DRAFT", "SUBMITTED", "SUBMIT_ADMISSION", "ANONYMOUS", "5", null, null,
                        null, occurredAt)));
        assertEquals("操作人类型不合法：ANONYMOUS", invalidOperator.getMessage());
    }

    @Test
    void createRetentionPolicyVersionsAndEnforcesRetentionConstraints()
    {
        when(retentionMapper.selectMaxVersionByCode("SUPPLIER_MASTER")).thenReturn(1);
        AtomicReference<ScmDataRetentionPolicy> saved = new AtomicReference<>();
        when(retentionMapper.insert(any(ScmDataRetentionPolicy.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });
        LocalDateTime effectiveAt = LocalDateTime.of(2026, 12, 1, 0, 0);
        RetentionPolicyVO created = service.createRetentionPolicy(
                new RetentionPolicyCreateRequest("SUPPLIER_MASTER", "供应商主档保留",
                        "SUPPLIER_MASTER", "SUPPLIER_PROFILE", "FIXED_DAYS", 365, 1, 0, 1,
                        effectiveAt, null, "保留历史版本，归档不等于删除"), 4L);
        assertEquals(2, created.policyVersion());
        assertEquals("ACTIVE", created.policyStatus());
        assertEquals(365, created.retentionDays());
        assertEquals(1, created.archiveEnabled());
        assertEquals(0, created.deleteEnabled());
        assertEquals(1, created.legalHoldEnabled());
        assertEquals(4L, created.createdBy());
        verify(retentionMapper).insert(any(ScmDataRetentionPolicy.class));

        ServiceException missingDays = assertThrows(ServiceException.class,
                () -> service.createRetentionPolicy(new RetentionPolicyCreateRequest("SUPPLIER_MASTER",
                        "缺少天数", "SUPPLIER_MASTER", "SUPPLIER_PROFILE", "FIXED_DAYS", null, 1,
                        0, 1, effectiveAt, null, null), 4L));
        assertEquals("固定期限保留策略必须设置保留天数", missingDays.getMessage());

        when(retentionMapper.selectMaxVersionByCode("PORTAL_LOG")).thenReturn(null);
        RetentionPolicyVO permanent = service.createRetentionPolicy(
                new RetentionPolicyCreateRequest("PORTAL_LOG", "门户日志长期保留", "SUPPLIER_PORTAL",
                        "PORTAL_REQUEST_LOG", "PERMANENT", null, null, null, null, effectiveAt,
                        null, "归档不等于删除"), 4L);
        assertEquals(1, permanent.policyVersion());
        assertEquals(0, permanent.archiveEnabled());
        assertEquals(0, permanent.deleteEnabled());
        assertEquals(0, permanent.legalHoldEnabled());
        assertNull(permanent.retentionDays());
        verify(retentionMapper, times(2)).insert(any(ScmDataRetentionPolicy.class));
        boolean hasDelete = Arrays.stream(IScmDataGovernanceService.class.getMethods())
                .anyMatch(method -> method.getName().toLowerCase().contains("delete"));
        assertFalse(hasDelete);
    }
}
