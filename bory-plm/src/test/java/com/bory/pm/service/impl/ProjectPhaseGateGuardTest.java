package com.bory.pm.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.core.domain.entity.DictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.constant.ProjectConstants;
import com.bory.pm.domain.ProjectGateReview;
import com.bory.pm.domain.ProjectPhase;
import com.bory.pm.domain.dto.GateReviewSaveDTO;
import com.bory.pm.domain.dto.PhaseGateDTO;
import com.bory.pm.domain.dto.PhaseSaveDTO;
import com.bory.pm.mapper.ProjectGateReviewMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.service.IProjectService;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDictTypeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BORY-12-0332（Q116）：阶段门禁单向回写与代签旁路封堵。
 * <p>
 * gateResult 只能经 submitReview 由评审记录单向回写：createPhase 禁止预置、updatePhase 拒绝
 * 跨值直改、updateGateResult 手工登记通道废止；completePhase 不再采信 phase.gate_result，
 * 改查最近一条评审记录（结果 PASS/CONDITIONAL_PASS 且评审人≠操作者）；submitReview 评审人
 * 只能署当前登录人本人，封堵代签。
 */
class ProjectPhaseGateGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long PHASE_ID = 21L;
    /** 推进完成阶段的当前操作者（项目经理） */
    private static final Long OPERATOR = 111L;
    /** 另一名真实评审人 */
    private static final Long REVIEWER = 222L;

    private ProjectPhaseMapper phaseMapper;
    private ProjectGateReviewMapper gateReviewMapper;
    private IProjectService projectService;
    private BusinessNumberService businessNumberService;
    private IDictTypeService dictTypeService;
    private ProjectPhaseServiceImpl phaseService;
    private ProjectGateReviewServiceImpl reviewService;

    @BeforeEach
    void setUp()
    {
        // 守卫内的 Lambda 条件依赖已注册的表元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProjectPhase.class);
        TableInfoHelper.initTableInfo(assistant, ProjectGateReview.class);

        phaseMapper = mock(ProjectPhaseMapper.class);
        gateReviewMapper = mock(ProjectGateReviewMapper.class);
        projectService = mock(IProjectService.class);
        businessNumberService = mock(BusinessNumberService.class);
        dictTypeService = mock(IDictTypeService.class);
        phaseService = new ProjectPhaseServiceImpl(phaseMapper, gateReviewMapper,
                projectService, businessNumberService, dictTypeService);
        reviewService = new ProjectGateReviewServiceImpl(gateReviewMapper, phaseMapper,
                projectService, businessNumberService, dictTypeService, mock(ObjectMapper.class));
    }

    private static ProjectPhase phase(String status, Integer gateRequired, String gateResult)
    {
        ProjectPhase phase = new ProjectPhase();
        phase.setId(PHASE_ID);
        phase.setProjectId(PROJECT_ID);
        phase.setPhaseName("设计阶段");
        phase.setStatus(status);
        phase.setGateRequired(gateRequired);
        phase.setGateResult(gateResult);
        phase.setAllowNextPhase(ProjectConstants.GATE_PASS.equals(gateResult)
                || ProjectConstants.GATE_CONDITIONAL_PASS.equals(gateResult) ? 1 : 0);
        phase.setVersion(1);
        return phase;
    }

    private static ProjectGateReview review(Long id, String result, Long reviewerUserId)
    {
        ProjectGateReview review = new ProjectGateReview();
        review.setId(id);
        review.setProjectId(PROJECT_ID);
        review.setPhaseId(PHASE_ID);
        review.setReviewType("EXIT");
        review.setReviewResult(result);
        review.setReviewerUserId(reviewerUserId);
        review.setReviewedAt(java.time.LocalDateTime.now());
        return review;
    }

    private static PhaseSaveDTO saveDto()
    {
        PhaseSaveDTO dto = new PhaseSaveDTO();
        dto.setId(PHASE_ID);
        dto.setProjectId(PROJECT_ID);
        dto.setVersion(1);
        return dto;
    }

    private void stubDict(String... values)
    {
        List<DictData> dictData = new java.util.ArrayList<>();
        for (String value : values)
        {
            DictData item = new DictData();
            item.setDictValue(value);
            dictData.add(item);
        }
        when(dictTypeService.selectDictDataByType(any(String.class))).thenReturn(dictData);
    }

    /* ================= updatePhase / createPhase 旁路 ================= */

    @Test
    void createPhase_preseededGateResultRejected()
    {
        PhaseSaveDTO dto = new PhaseSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setPhaseName("设计阶段");
        dto.setGateResult(ProjectConstants.GATE_PASS);

        ServiceException ex = assertThrows(ServiceException.class, () -> phaseService.createPhase(dto));
        assertTrue(ex.getMessage().contains("阶段评审记录回写"));
        verify(phaseMapper, never()).insert(any(ProjectPhase.class));
    }

    @Test
    void updatePhase_directGateResultSetRejected()
    {
        // 旁路面：库内 gate_result 为空，DTO 直接填 PASS 试图放行下一阶段
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, null));
        PhaseSaveDTO dto = saveDto();
        dto.setGateResult(ProjectConstants.GATE_PASS);

        ServiceException ex = assertThrows(ServiceException.class, () -> phaseService.updatePhase(dto));
        assertTrue(ex.getMessage().contains("阶段评审记录回写"));
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
    }

    @Test
    void updatePhase_clearGateResultRejected()
    {
        // 反向旁路：置空 gate_result 后配合 gate_required=0 重算 allow_next_phase 同样被拒
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_PASS));
        PhaseSaveDTO dto = saveDto();
        dto.setGateResult("");

        assertThrows(ServiceException.class, () -> phaseService.updatePhase(dto));
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
    }

    @Test
    void updatePhase_echoUnchangedGateResultAllowed()
    {
        // 兼容口径：整单回显与库内当前值一致 → 无操作放行，且不触碰 gate/allow 字段
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_FAIL));
        when(phaseMapper.updateById(any(ProjectPhase.class))).thenReturn(1);
        PhaseSaveDTO dto = saveDto();
        dto.setGateResult(ProjectConstants.GATE_FAIL);
        dto.setPhaseName("改名");

        assertTrue(phaseService.updatePhase(dto));
        ArgumentCaptor<ProjectPhase> captor = ArgumentCaptor.forClass(ProjectPhase.class);
        verify(phaseMapper).updateById(captor.capture());
        assertEquals(ProjectConstants.GATE_FAIL, captor.getValue().getGateResult());
        assertEquals(0, captor.getValue().getAllowNextPhase().intValue());
    }

    @Test
    void updateGateResult_manualRegistrationRetired()
    {
        PhaseGateDTO dto = new PhaseGateDTO();
        dto.setGateResult(ProjectConstants.GATE_PASS);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> phaseService.updateGateResult(PHASE_ID, dto));
        assertTrue(ex.getMessage().contains("/pm/gate"));
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
        verify(phaseMapper, never()).selectById(anyLong());
    }

    /* ================= completePhase 评审记录校验 ================= */

    @Test
    void completePhase_gateResultWithoutReviewRecordRejected()
    {
        // 历史旁路面：phase.gate_result=PASS 但库内无任何评审记录 → 不再放行
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_PASS));
        when(gateReviewMapper.selectList(any(Wrapper.class))).thenReturn(List.of());

        ServiceException ex = assertThrows(ServiceException.class, () -> phaseService.completePhase(PHASE_ID));
        assertTrue(ex.getMessage().contains("不存在阶段评审记录"));
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
    }

    @Test
    void completePhase_latestReviewFailRejected()
    {
        // 早期 PASS 之后又评了 FAIL：以最近一条为准
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_PASS));
        when(gateReviewMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(review(2L, ProjectConstants.GATE_FAIL, REVIEWER)));

        assertThrows(ServiceException.class, () -> phaseService.completePhase(PHASE_ID));
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
    }

    @Test
    void completePhase_selfReviewRejected()
    {
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_PASS));
        when(gateReviewMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(review(2L, ProjectConstants.GATE_PASS, OPERATOR)));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> phaseService.completePhase(PHASE_ID));
            assertTrue(ex.getMessage().contains("同一人"));
        }
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
    }

    @Test
    void completePhase_reviewWithoutReviewerRejected()
    {
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_CONDITIONAL_PASS));
        when(gateReviewMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(review(2L, ProjectConstants.GATE_CONDITIONAL_PASS, null)));

        assertThrows(ServiceException.class, () -> phaseService.completePhase(PHASE_ID));
        verify(phaseMapper, never()).updateById(any(ProjectPhase.class));
    }

    @Test
    void completePhase_otherReviewerConditionalPassAllowed()
    {
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, ProjectConstants.GATE_CONDITIONAL_PASS));
        when(gateReviewMapper.selectList(any(Wrapper.class)))
                .thenReturn(List.of(review(2L, ProjectConstants.GATE_CONDITIONAL_PASS, REVIEWER)));
        when(phaseMapper.updateById(any(ProjectPhase.class))).thenReturn(1);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            assertTrue(phaseService.completePhase(PHASE_ID));
        }
        ArgumentCaptor<ProjectPhase> captor = ArgumentCaptor.forClass(ProjectPhase.class);
        verify(phaseMapper).updateById(captor.capture());
        assertEquals(ProjectConstants.PHASE_COMPLETED, captor.getValue().getStatus());
    }

    @Test
    void completePhase_gateNotRequiredSkipsReviewCheck()
    {
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 0, null));
        when(phaseMapper.updateById(any(ProjectPhase.class))).thenReturn(1);

        assertTrue(phaseService.completePhase(PHASE_ID));
        verify(gateReviewMapper, never()).selectList(any(Wrapper.class));
    }

    /* ================= submitReview 代签封堵 ================= */

    private static GateReviewSaveDTO reviewDto(String result, Long reviewerUserId)
    {
        GateReviewSaveDTO dto = new GateReviewSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setPhaseId(PHASE_ID);
        dto.setReviewResult(result);
        dto.setReviewerUserId(reviewerUserId);
        return dto;
    }

    @Test
    void submitReview_reviewerImpersonationRejected()
    {
        // 代签面：操作者以他人 userId 提交 PASS，再自己完成阶段——在提交侧即被拒
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, null));
        stubDict(ProjectConstants.GATE_PASS, ProjectConstants.GATE_FAIL, ProjectConstants.GATE_CONDITIONAL_PASS);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> reviewService.submitReview(reviewDto(ProjectConstants.GATE_PASS, REVIEWER)));
            assertTrue(ex.getMessage().contains("本人"));
        }
        verify(gateReviewMapper, never()).insert(any(ProjectGateReview.class));
        verify(phaseMapper, never()).update(any(), any());
    }

    @Test
    void submitReview_defaultReviewerIsSelfAndWritesBackGate()
    {
        when(phaseMapper.selectById(PHASE_ID))
                .thenReturn(phase(ProjectConstants.PHASE_IN_PROGRESS, 1, null));
        when(businessNumberService.generate(any(String.class), any())).thenReturn("PRV-00001");
        stubDict(ProjectConstants.GATE_PASS, ProjectConstants.GATE_FAIL, ProjectConstants.GATE_CONDITIONAL_PASS);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(OPERATOR);
            reviewService.submitReview(reviewDto(ProjectConstants.GATE_PASS, null));
        }
        ArgumentCaptor<ProjectGateReview> captor = ArgumentCaptor.forClass(ProjectGateReview.class);
        verify(gateReviewMapper).insert(captor.capture());
        assertEquals(OPERATOR, captor.getValue().getReviewerUserId());
        assertEquals(1, captor.getValue().getNextPhaseAllowed().intValue());
        // 评审结果单向回写阶段 gate_result / allow_next_phase
        verify(phaseMapper).update(isNull(), any());
    }
}
