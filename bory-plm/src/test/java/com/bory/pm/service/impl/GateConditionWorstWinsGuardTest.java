package com.bory.pm.service.impl;

import java.time.LocalDateTime;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 阶段门 worst-wins P0 修复守卫（pm-spec §5，PM-T04/PM-T13 验收用例）。
 * <p>
 * 修复前 CONDITIONAL_PASS 与 PASS 等价放行（GATE_PASS_SET 同集合）；修复后：
 * PASS 直通；CONDITIONAL_PASS 需 pm:gate:conditional 单独授权，且结构化整改项
 * [{item,category,waivable,satisfied,dueDate,owner}] 满足 worst-wins 判定
 * ——MANDATORY/PROFESSIONAL_VETO 未解除一律不放行，GENERAL 未解除须责任人+期限，
 * 解析不出的旧自由文本保守不放行（只记日志不抛错）。
 *
 * @author bory
 */
class GateConditionWorstWinsGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long PHASE_ID = 21L;

    private ProjectGateReviewMapper gateReviewMapper;
    private ProjectPhaseMapper phaseMapper;
    private ProjectGateReviewServiceImpl reviewService;
    private ProjectPhaseServiceImpl phaseService;
    private ProjectGateReviewMapper phaseGateReviewMapper;
    private ProjectPhaseMapper phaseStatusMapper;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProjectGateReview.class);
        TableInfoHelper.initTableInfo(assistant, ProjectPhase.class);

        gateReviewMapper = mock(ProjectGateReviewMapper.class);
        phaseMapper = mock(ProjectPhaseMapper.class);
        IDictTypeService dictTypeService = mock(IDictTypeService.class);
        List<DictData> gateDict = List.of(dict("PASS"), dict("CONDITIONAL_PASS"), dict("FAIL"));
        when(dictTypeService.selectDictDataByType("erp_pm_gate_result")).thenReturn(gateDict);
        BusinessNumberService businessNumberService = mock(BusinessNumberService.class);
        when(businessNumberService.generate(any(String.class), any())).thenReturn("REV-202612-00001");
        reviewService = new ProjectGateReviewServiceImpl(gateReviewMapper, phaseMapper,
                mock(IProjectService.class), businessNumberService, dictTypeService, new ObjectMapper());

        phaseStatusMapper = mock(ProjectPhaseMapper.class);
        phaseGateReviewMapper = mock(ProjectGateReviewMapper.class);
        phaseService = new ProjectPhaseServiceImpl(phaseStatusMapper, phaseGateReviewMapper,
                mock(IProjectService.class), mock(BusinessNumberService.class), dictTypeService);
    }

    private static DictData dict(String value)
    {
        DictData data = new DictData();
        data.setDictValue(value);
        return data;
    }

    /* ================= 判定器矩阵 ================= */

    @Test
    void emptyOrNullConditionsAllowPass()
    {
        // 既有守卫语义保持：CONDITIONAL_PASS 未附整改项 = 无阻断项
        assertNull(GateConditionEvaluator.blockingReason(null));
        assertNull(GateConditionEvaluator.blockingReason(""));
        assertNull(GateConditionEvaluator.blockingReason("[]"));
        assertTrue(GateConditionEvaluator.conditionalPassAllows(null));
    }

    @Test
    void mandatoryUnsatisfiedBlocksEvenIfAllOthersFine()
    {
        // PM-T04：强制条件未解除一律不放行（worst-wins 一否全否）
        String json = "[{\"item\":\"安全整改\",\"category\":\"MANDATORY\",\"waivable\":true,"
                + "\"satisfied\":false},{\"item\":\"文档补充\",\"category\":\"GENERAL\","
                + "\"waivable\":true,\"satisfied\":true}]";
        assertNotNull(GateConditionEvaluator.blockingReason(json));
        assertFalse(GateConditionEvaluator.conditionalPassAllows(json));
    }

    @Test
    void professionalVetoUnsatisfiedCannotBeBypassed()
    {
        // PM-T13：专业否决不能绕——即使负责人已批准豁免（waivable=true）也不放行
        String json = "[{\"item\":\"可靠性风险未解除\",\"category\":\"PROFESSIONAL_VETO\","
                + "\"waivable\":true,\"satisfied\":false,\"owner\":\"赵六\",\"dueDate\":\"2026-12-31\"}]";
        assertNotNull(GateConditionEvaluator.blockingReason(json));
    }

    @Test
    void mandatorySatisfiedDoesNotBlock()
    {
        String json = "[{\"item\":\"安全整改\",\"category\":\"MANDATORY\",\"satisfied\":true}]";
        assertNull(GateConditionEvaluator.blockingReason(json));
    }

    @Test
    void generalUnsatisfiedNeedsOwnerAndDueDate()
    {
        String withOwnerDue = "[{\"item\":\"非关键遗留\",\"category\":\"GENERAL\","
                + "\"waivable\":true,\"satisfied\":false,\"owner\":\"钱七\",\"dueDate\":\"2026-12-31\"}]";
        assertNull(GateConditionEvaluator.blockingReason(withOwnerDue));

        String missingOwner = "[{\"item\":\"非关键遗留\",\"category\":\"GENERAL\","
                + "\"waivable\":true,\"satisfied\":false,\"dueDate\":\"2026-12-31\"}]";
        assertNotNull(GateConditionEvaluator.blockingReason(missingOwner));

        String missingDue = "[{\"item\":\"非关键遗留\",\"category\":\"GENERAL\","
                + "\"waivable\":true,\"satisfied\":false,\"owner\":\"钱七\"}]";
        assertNotNull(GateConditionEvaluator.blockingReason(missingDue));
    }

    @Test
    void unknownCategoryOrNonWaivableTreatedConservatively()
    {
        String unknownCategory = "[{\"item\":\"待定\",\"category\":\"WHATEVER\","
                + "\"waivable\":true,\"satisfied\":false,\"owner\":\"孙八\",\"dueDate\":\"2026-12-31\"}]";
        assertNotNull(GateConditionEvaluator.blockingReason(unknownCategory));

        String nonWaivableGeneral = "[{\"item\":\"客户强制要求\",\"category\":\"GENERAL\","
                + "\"waivable\":false,\"satisfied\":false,\"owner\":\"孙八\",\"dueDate\":\"2026-12-31\"}]";
        assertNotNull(GateConditionEvaluator.blockingReason(nonWaivableGeneral));
    }

    @Test
    void legacyFreeTextBlocksConservativelyWithoutError()
    {
        // 旧自由文本（非 JSON 数组）：保守视为不可豁免未完成，不抛解析错误
        String legacy = GateConditionEvaluator.blockingReason("待整改：现场 5S 未达标");
        assertNotNull(legacy);
        assertTrue(legacy.contains("保守"));
        assertNotNull(GateConditionEvaluator.blockingReason("{\"note\":\"自由对象不是数组\"}"));
    }

    /* ================= submitReview 放行列（PM-T04/PM-T13 语义） ================= */

    private GateReviewSaveDTO conditionalDto(String conditionItems)
    {
        GateReviewSaveDTO dto = new GateReviewSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setPhaseId(PHASE_ID);
        dto.setReviewResult("CONDITIONAL_PASS");
        dto.setConditionItems(conditionItems);
        return dto;
    }

    private ProjectPhase phaseForReview()
    {
        ProjectPhase phase = new ProjectPhase();
        phase.setId(PHASE_ID);
        phase.setProjectId(PROJECT_ID);
        phase.setGateRequired(1);
        phase.setStatus(ProjectConstants.PHASE_IN_PROGRESS);
        when(phaseMapper.selectById(PHASE_ID)).thenReturn(phase);
        return phase;
    }

    @Test
    void conditionalPassWithoutPermiRejected()
    {
        phaseForReview();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(() -> SecurityUtils.hasPermi(ProjectConstants.PERMI_GATE_CONDITIONAL))
                    .thenReturn(false);
            ServiceException e = assertThrows(ServiceException.class,
                    () -> reviewService.submitReview(conditionalDto("[]")));
            assertTrue(e.getMessage().contains(ProjectConstants.PERMI_GATE_CONDITIONAL));
        }
    }

    @Test
    void conditionalPassWithUnsatisfiedMandatoryWritesZero()
    {
        // PM-T04：强制项未解除 → next_phase_allowed=0（修复前与 PASS 等价=1）
        phaseForReview();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(() -> SecurityUtils.hasPermi(ProjectConstants.PERMI_GATE_CONDITIONAL))
                    .thenReturn(true);
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            reviewService.submitReview(conditionalDto(
                    "[{\"item\":\"安全整改\",\"category\":\"MANDATORY\",\"waivable\":true,"
                            + "\"satisfied\":false}]"));
        }
        ArgumentCaptor<ProjectGateReview> captor = ArgumentCaptor.forClass(ProjectGateReview.class);
        verify(gateReviewMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getNextPhaseAllowed());
    }

    @Test
    void conditionalPassWithUnsatisfiedVetoWritesZero()
    {
        // PM-T13：专业否决未解除不能绕
        phaseForReview();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(() -> SecurityUtils.hasPermi(ProjectConstants.PERMI_GATE_CONDITIONAL))
                    .thenReturn(true);
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            reviewService.submitReview(conditionalDto(
                    "[{\"item\":\"专业否决未解除\",\"category\":\"PROFESSIONAL_VETO\","
                            + "\"waivable\":false,\"satisfied\":false}]"));
        }
        ArgumentCaptor<ProjectGateReview> captor = ArgumentCaptor.forClass(ProjectGateReview.class);
        verify(gateReviewMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getNextPhaseAllowed());
    }

    @Test
    void conditionalPassWithClearedGeneralConditionsWritesOne()
    {
        phaseForReview();
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(() -> SecurityUtils.hasPermi(ProjectConstants.PERMI_GATE_CONDITIONAL))
                    .thenReturn(true);
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            reviewService.submitReview(conditionalDto(
                    "[{\"item\":\"非关键遗留\",\"category\":\"GENERAL\",\"waivable\":true,"
                            + "\"satisfied\":false,\"owner\":\"钱七\",\"dueDate\":\"2026-12-31\"}]"));
        }
        ArgumentCaptor<ProjectGateReview> captor = ArgumentCaptor.forClass(ProjectGateReview.class);
        verify(gateReviewMapper).insert(captor.capture());
        assertEquals(1, captor.getValue().getNextPhaseAllowed());
    }

    @Test
    void passWritesOneWithoutConditionalPermi()
    {
        phaseForReview();
        GateReviewSaveDTO dto = conditionalDto(null);
        dto.setReviewResult("PASS");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            // PASS 直通：不需要 pm:gate:conditional（hasPermi 未桩默认为 false 也放行）
            reviewService.submitReview(dto);
        }
        ArgumentCaptor<ProjectGateReview> captor = ArgumentCaptor.forClass(ProjectGateReview.class);
        verify(gateReviewMapper).insert(captor.capture());
        assertEquals(1, captor.getValue().getNextPhaseAllowed());
    }

    @Test
    void failWritesZero()
    {
        phaseForReview();
        GateReviewSaveDTO dto = conditionalDto(null);
        dto.setReviewResult("FAIL");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            reviewService.submitReview(dto);
        }
        ArgumentCaptor<ProjectGateReview> captor = ArgumentCaptor.forClass(ProjectGateReview.class);
        verify(gateReviewMapper).insert(captor.capture());
        assertEquals(0, captor.getValue().getNextPhaseAllowed());
    }

    /* ================= completePhase 守卫（阶段侧同源判定） ================= */

    private void stubLatestReview(String reviewResult, String conditionItems)
    {
        ProjectPhase phase = new ProjectPhase();
        phase.setId(PHASE_ID);
        phase.setProjectId(PROJECT_ID);
        phase.setGateRequired(1);
        phase.setStatus(ProjectConstants.PHASE_IN_PROGRESS);
        when(phaseStatusMapper.selectById(PHASE_ID)).thenReturn(phase);
        when(phaseStatusMapper.updateById(any(ProjectPhase.class))).thenReturn(1);

        ProjectGateReview review = new ProjectGateReview();
        review.setId(61L);
        review.setPhaseId(PHASE_ID);
        review.setReviewResult(reviewResult);
        review.setConditionItems(conditionItems);
        review.setReviewerUserId(9L);
        review.setReviewedAt(LocalDateTime.now());
        when(phaseGateReviewMapper.selectList(any(Wrapper.class))).thenReturn(List.of(review));
    }

    @Test
    void completePhaseBlockedByUnsatisfiedMandatoryCondition()
    {
        stubLatestReview("CONDITIONAL_PASS",
                "[{\"item\":\"安全整改\",\"category\":\"MANDATORY\",\"satisfied\":false}]");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(8L);
            ServiceException e = assertThrows(ServiceException.class,
                    () -> phaseService.completePhase(PHASE_ID));
            assertTrue(e.getMessage().contains("有条件通过"));
        }
    }

    @Test
    void completePhaseBlockedByUnsatisfiedProfessionalVeto()
    {
        // PM-T13：完成阶段通道同样不能绕专业否决（worst-wins 两入口一致）
        stubLatestReview("CONDITIONAL_PASS",
                "[{\"item\":\"专业否决\",\"category\":\"PROFESSIONAL_VETO\",\"satisfied\":false,"
                        + "\"owner\":\"钱七\",\"dueDate\":\"2026-12-31\"}]");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(8L);
            assertThrows(ServiceException.class, () -> phaseService.completePhase(PHASE_ID));
        }
    }

    @Test
    void completePhaseBlockedByLegacyFreeTextConditions()
    {
        stubLatestReview("CONDITIONAL_PASS", "现场 5S 待整改（旧自由文本）");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(8L);
            assertThrows(ServiceException.class, () -> phaseService.completePhase(PHASE_ID));
        }
    }

    @Test
    void completePhaseAllowsConditionalPassWithClearedConditions()
    {
        stubLatestReview("CONDITIONAL_PASS",
                "[{\"item\":\"非关键遗留\",\"category\":\"GENERAL\",\"waivable\":true,"
                        + "\"satisfied\":false,\"owner\":\"钱七\",\"dueDate\":\"2026-12-31\"},"
                        + "{\"item\":\"强制项\",\"category\":\"MANDATORY\",\"satisfied\":true}]");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(8L);
            assertTrue(phaseService.completePhase(PHASE_ID));
        }
    }
}
