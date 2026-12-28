package com.bory.mes.production.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.esop.port.SopContentQueryPort;
import com.bory.common.esop.port.SopMasterSummary;
import com.bory.common.exception.ServiceException;
import com.bory.mes.production.domain.MesEsopExecution;
import com.bory.mes.production.domain.MesEsopExecutionStep;
import com.bory.mes.production.domain.MesEsopIssue;
import com.bory.mes.production.domain.dto.EsopIssueDTO;
import com.bory.mes.production.domain.vo.EsopIssueHistoryVO;
import com.bory.mes.production.domain.vo.EsopResumeCheckVO;
import com.bory.mes.production.mapper.MesEsopExecutionMapper;
import com.bory.mes.production.mapper.MesEsopExecutionStepMapper;
import com.bory.mes.production.mapper.MesEsopIssueMapper;
import com.bory.mes.production.service.esop.EsopConstants;
import com.bory.system.number.service.BusinessNumberService;

import org.apache.ibatis.builder.MapperBuilderAssistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 异常单查询/命令守卫（FE-06 补口）：history 单轮重建（FE-G47/G63 无状态日志表）、
 * resume-check 三值核验（无载体项 pass=null，存在 false 即不可恢复）、
 * close 决策变体（FIXED 保 U03 硬前置；REJECTED 无效关闭免版本但理由必填）、
 * selectById ownerUserId 端口回填（端口缺席/悬空不阻断）。
 */
class EsopIssueCloseQueryGuardTest
{
    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 28, 8, 0, 0);
    private static final LocalDateTime T2 = LocalDateTime.of(2026, 12, 28, 9, 0, 0);
    private static final LocalDateTime T3 = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    private MesEsopIssueMapper issueMapper;
    private MesEsopExecutionStepMapper stepMapper;
    private MesEsopExecutionMapper executionMapper;
    private ObjectProvider<SopContentQueryPort> portProvider;
    private SopContentQueryPort port;
    private EsopIssueServiceImpl service;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp()
    {
        for (Class<?> c : List.of(MesEsopIssue.class, MesEsopExecutionStep.class, MesEsopExecution.class))
        {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), c);
        }
        issueMapper = mock(MesEsopIssueMapper.class);
        stepMapper = mock(MesEsopExecutionStepMapper.class);
        executionMapper = mock(MesEsopExecutionMapper.class);
        portProvider = mock(ObjectProvider.class);
        port = mock(SopContentQueryPort.class);
        when(portProvider.getIfAvailable()).thenReturn(port);
        when(issueMapper.updateById(any(MesEsopIssue.class))).thenReturn(1);
        service = new EsopIssueServiceImpl(issueMapper, stepMapper, executionMapper,
                mock(BusinessNumberService.class), portProvider);
    }

    private static MesEsopIssue baseIssue()
    {
        MesEsopIssue issue = new MesEsopIssue();
        issue.setId(100L);
        issue.setIssueNo("ESOP_ISSUE-0001");
        issue.setIssueType(EsopConstants.ISSUE_TYPE_CONTENT_ERROR);
        issue.setIssueStatus(EsopConstants.ISSUE_FIXING);
        issue.setSubStatus("PROCESSING");
        issue.setSeverity("MEDIUM");
        issue.setVersion(0);
        return issue;
    }

    // ---------------- history（单轮重建） ----------------

    @Test
    void historyRebuildsSingleRoundTimelineFromTraceFields()
    {
        MesEsopIssue issue = baseIssue();
        issue.setGmtCreate(java.util.Date.from(T1.atZone(java.time.ZoneId.systemDefault()).toInstant()));
        issue.setReporterId(11L);
        issue.setHandlerUserId(22L);
        issue.setReassignBy(33L);
        issue.setReassignTime(T2);
        issue.setReassignReason("原处理人休假");
        issue.setHandledBy(22L);
        issue.setHandledTime(T3);
        issue.setRootCause("版本步骤缺失");
        issue.setActionTaken("补步骤并送审");
        issue.setReviewerId(44L);
        issue.setReviewTime(T3.plusHours(1));
        issue.setReviewComment("REJECT:证据不足");
        issue.setReopenCount(1);
        when(issueMapper.selectById(100L)).thenReturn(issue);

        List<EsopIssueHistoryVO> nodes = service.history(100L);
        List<String> codes = nodes.stream().map(EsopIssueHistoryVO::getNode).toList();
        assertEquals(List.of("REPORTED", "ASSIGNED", "REASSIGNED", "PROCESSING", "REVIEW", "REOPEN"), codes);
        assertEquals("REJECT:证据不足", nodes.get(4).getNote());
        assertTrue(nodes.get(4).getNodeName().contains("驳回"));
        assertNull(nodes.get(1).getTime()); // 首次指派无时刻载体
        assertFalse(codes.contains("CLOSE")); // 未关闭不出现关闭节点
    }

    @Test
    void historyRejectsUnknownIssue()
    {
        when(issueMapper.selectById(404L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.history(404L));
    }

    // ---------------- close 决策变体 ----------------

    @Test
    void closeRejectedVariantSkipsVersionButRequiresReason()
    {
        MesEsopIssue issue = baseIssue();
        when(issueMapper.selectById(100L)).thenReturn(issue);
        EsopIssueDTO dto = new EsopIssueDTO();
        dto.setIssueId(100L);
        dto.setCloseDecision("REJECTED");
        assertThrows(ServiceException.class, () -> service.close(dto), "无效关闭理由必填");

        dto.setCloseReason("复核判定为误报，SOP 无缺陷");
        assertEquals(1, service.close(dto));
        ArgumentCaptor<MesEsopIssue> cap = ArgumentCaptor.forClass(MesEsopIssue.class);
        verify(issueMapper).updateById(cap.capture());
        MesEsopIssue upd = cap.getValue();
        assertEquals(EsopConstants.ISSUE_CLOSED, upd.getIssueStatus());
        assertEquals("REJECTED", upd.getSubStatus());
        assertNull(upd.getFixedVersionId());
        assertTrue(upd.getRemark().contains("误报"));
    }

    @Test
    void closeFixedVariantKeepsU03HardGuards()
    {
        MesEsopIssue issue = baseIssue(); // 子态 PROCESSING（未复核通过）
        when(issueMapper.selectById(100L)).thenReturn(issue);
        EsopIssueDTO dto = new EsopIssueDTO();
        dto.setIssueId(100L);
        assertThrows(ServiceException.class, () -> service.close(dto), "FIXED 缺省仍须 fixedVersionId");

        dto.setFixedVersionId(9L);
        assertThrows(ServiceException.class, () -> service.close(dto), "复核未通过不得关闭");

        issue.setSubStatus("RESOLVED");
        assertEquals(1, service.close(dto));
        ArgumentCaptor<MesEsopIssue> cap = ArgumentCaptor.forClass(MesEsopIssue.class);
        verify(issueMapper).updateById(cap.capture());
        assertEquals("CLOSED", cap.getValue().getSubStatus());
        assertEquals(9L, cap.getValue().getFixedVersionId());
    }

    @Test
    void closeRejectsUnknownDecision()
    {
        when(issueMapper.selectById(100L)).thenReturn(baseIssue());
        EsopIssueDTO dto = new EsopIssueDTO();
        dto.setIssueId(100L);
        dto.setCloseDecision("FORCE");
        assertThrows(ServiceException.class, () -> service.close(dto));
    }

    // ---------------- resume-check（三值核验） ----------------

    @Test
    void resumeCheckFailsOnReviewRejectAndReportsUnknownCarriers()
    {
        MesEsopIssue issue = baseIssue();
        issue.setReviewerId(44L);
        issue.setReviewComment("REJECT:证据不足");
        issue.setRootCause("rc");
        issue.setActionTaken("at");
        issue.setBlockingLevel("L2");
        issue.setExecutionStepId(700L);
        when(issueMapper.selectById(100L)).thenReturn(issue);
        MesEsopExecutionStep step = new MesEsopExecutionStep();
        step.setId(700L);
        step.setExecutionId(800L);
        when(stepMapper.selectById(700L)).thenReturn(step);
        MesEsopExecution execution = new MesEsopExecution();
        execution.setId(800L);
        execution.setExecStatus(EsopConstants.EXEC_SUSPENDED);
        when(executionMapper.selectById(800L)).thenReturn(execution);

        EsopResumeCheckVO vo = service.resumeCheck(100L);
        assertEquals(EsopConstants.EXEC_SUSPENDED, vo.getExecStatus());
        assertEquals(4, vo.getItems().size());
        assertEquals(List.of("professionalApproved", "requiredEvidenceComplete",
                "blockingConditionsCleared", "contextRevalidated"),
                vo.getItems().stream().map(EsopResumeCheckVO.Item::getKey).toList());
        // 复核驳回 → 第 1 项 false；2/3/4 项无载体 → null
        assertEquals(Boolean.FALSE, vo.getItems().get(0).getPass());
        assertNull(vo.getItems().get(1).getPass());
        assertNull(vo.getItems().get(2).getPass());
        assertNull(vo.getItems().get(3).getPass());
        assertEquals(Boolean.FALSE, vo.getCanResume());
    }

    @Test
    void resumeCheckApprovedWithoutBlockingLeavesOnlyCarrierGaps()
    {
        MesEsopIssue issue = baseIssue();
        issue.setSubStatus("RESOLVED");
        issue.setReviewerId(44L);
        issue.setReviewComment("同意");
        issue.setRootCause("rc");
        issue.setActionTaken("at");
        when(issueMapper.selectById(100L)).thenReturn(issue);

        EsopResumeCheckVO vo = service.resumeCheck(100L);
        assertEquals(Boolean.TRUE, vo.getItems().get(0).getPass());   // 复核已通过
        assertNull(vo.getItems().get(1).getPass());                    // 证据完成度无载体
        assertEquals(Boolean.TRUE, vo.getItems().get(2).getPass());   // 未设阻断
        assertNull(vo.getItems().get(3).getPass());                    // 重校验无回传载体
        // 一期载体下四项不可能全真：存在 null 即不可断言放行
        assertNull(vo.getCanResume());
    }

    // ---------------- ownerUserId 跨域回填 ----------------

    @Test
    void selectByIdBackfillsOwnerUserIdViaPortAndToleratesAbsence()
    {
        // 每次返回新鲜实体（避免同实例回填值串场）
        when(issueMapper.selectById(100L)).thenAnswer(inv -> {
            MesEsopIssue fresh = baseIssue();
            fresh.setSopId(5L);
            return fresh;
        });
        SopMasterSummary master = new SopMasterSummary();
        master.setSopId(5L);
        master.setOwnerUserId(77L);
        when(port.findMaster(5L)).thenReturn(master);
        assertEquals(77L, service.selectById(100L).getOwnerUserId());

        when(port.findMaster(5L)).thenReturn(null); // 主档悬空：不阻断，owner 保持空
        assertNull(service.selectById(100L).getOwnerUserId());

        when(portProvider.getIfAvailable()).thenReturn(null); // 端口缺席（sop 未装配）
        assertNull(service.selectById(100L).getOwnerUserId());
    }

    @Test
    void registerDefaultsAllSopDefectTypesToHighSeverity()
    {
        List<String> types = List.of(EsopConstants.ISSUE_TYPE_CONTENT_ERROR,
                EsopConstants.ISSUE_TYPE_NOT_MATCH_REALITY, EsopConstants.ISSUE_TYPE_MISSING_STEP,
                EsopConstants.ISSUE_TYPE_UNCLEAR);
        for (String type : types)
        {
            EsopIssueDTO dto = new EsopIssueDTO();
            dto.setIssueType(type);
            dto.setSopId(11L);
            dto.setIssueDesc("SOP 内容与现场不符");
            service.register(dto);
        }
        ArgumentCaptor<MesEsopIssue> cap = ArgumentCaptor.forClass(MesEsopIssue.class);
        verify(issueMapper, times(4)).insert(cap.capture());
        assertTrue(cap.getAllValues().stream().allMatch(i -> "HIGH".equals(i.getSeverity())));
    }

    @Test
    void rejectedClosedIssueCanStillBeReopened()
    {
        MesEsopIssue issue = baseIssue();
        issue.setIssueStatus(EsopConstants.ISSUE_CLOSED);
        issue.setSubStatus("REJECTED");
        issue.setReopenCount(0);
        when(issueMapper.selectById(100L)).thenReturn(issue);
        EsopIssueDTO dto = new EsopIssueDTO();
        dto.setIssueId(100L);
        dto.setReopenReason("现场再次复现");
        assertEquals(1, service.reopen(dto));
        ArgumentCaptor<MesEsopIssue> cap = ArgumentCaptor.forClass(MesEsopIssue.class);
        verify(issueMapper).updateById(cap.capture());
        assertEquals(EsopConstants.ISSUE_OPEN, cap.getValue().getIssueStatus());
        assertEquals(1, cap.getValue().getReopenCount());
    }
}
