package com.bory.pm.service.impl;

import java.lang.reflect.Field;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.BoryDomainEventBus;
import com.bory.common.utils.SecurityUtils;
import com.bory.pm.domain.ProjectGateReview;
import com.bory.pm.domain.ProjectPhase;
import com.bory.pm.domain.dto.GateReviewSaveDTO;
import com.bory.pm.domain.event.ProjectLifecycleEvent;
import com.bory.pm.mapper.ProjectGateReviewMapper;
import com.bory.pm.mapper.ProjectPhaseMapper;
import com.bory.pm.service.IProjectService;
import com.bory.common.core.domain.entity.DictData;
import com.bory.system.number.service.BusinessNumberService;
import com.bory.system.service.IDictTypeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * A02-007 一期守卫：门评审结论经 BoryDomainEventBus 门面发布 ProjectLifecycleEvent，
 * 载荷含 worst-wins 判定后的权威 nextPhaseAllowed；门面缺席（裸构造单测）不影响登记。
 *
 * @author bory
 */
class ProjectLifecycleEventGuardTest
{
    private static final Long PROJECT_ID = 7L;
    private static final Long PHASE_ID = 21L;

    private ProjectGateReviewMapper gateReviewMapper;
    private ProjectGateReviewServiceImpl reviewService;
    private BoryDomainEventBus eventBus;

    @BeforeEach
    void setUp() throws Exception
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProjectGateReview.class);
        TableInfoHelper.initTableInfo(assistant, ProjectPhase.class);

        gateReviewMapper = mock(ProjectGateReviewMapper.class);
        ProjectPhaseMapper phaseMapper = mock(ProjectPhaseMapper.class);
        ProjectPhase phase = new ProjectPhase();
        phase.setId(PHASE_ID);
        phase.setProjectId(PROJECT_ID);
        when(phaseMapper.selectById(PHASE_ID)).thenReturn(phase);

        IDictTypeService dictTypeService = mock(IDictTypeService.class);
        DictData pass = new DictData();
        pass.setDictValue("PASS");
        when(dictTypeService.selectDictDataByType("erp_pm_gate_result")).thenReturn(List.of(pass));
        BusinessNumberService businessNumberService = mock(BusinessNumberService.class);
        when(businessNumberService.generate(any(String.class), any())).thenReturn("REV-202612-00001");

        reviewService = new ProjectGateReviewServiceImpl(gateReviewMapper, phaseMapper,
                mock(IProjectService.class), businessNumberService, dictTypeService, new ObjectMapper());
        eventBus = mock(BoryDomainEventBus.class);
        Field field = ProjectGateReviewServiceImpl.class.getDeclaredField("eventBus");
        field.setAccessible(true);
        field.set(reviewService, eventBus);
    }

    @Test
    void gateReviewedEventCarriesAuthoritativeResult()
    {
        GateReviewSaveDTO dto = new GateReviewSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setPhaseId(PHASE_ID);
        dto.setReviewResult("PASS");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            reviewService.submitReview(dto);
        }
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventBus).publishEvent(captor.capture());
        ProjectLifecycleEvent event = assertInstanceOf(ProjectLifecycleEvent.class, captor.getValue());
        assertEquals("PROJECT_GATE_REVIEWED", event.getEventName());
        assertEquals(PROJECT_ID, event.getProjectId());
        assertEquals("PASS", event.getGateResult());
        assertEquals(1, event.getNextPhaseAllowed());
        assertEquals(9L, event.getOperatorId());
    }

    @Test
    void missingEventBusDoesNotBreakReview() throws Exception
    {
        Field field = ProjectGateReviewServiceImpl.class.getDeclaredField("eventBus");
        field.setAccessible(true);
        field.set(reviewService, null);
        GateReviewSaveDTO dto = new GateReviewSaveDTO();
        dto.setProjectId(PROJECT_ID);
        dto.setPhaseId(PHASE_ID);
        dto.setReviewResult("PASS");
        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class))
        {
            mocked.when(SecurityUtils::getUserId).thenReturn(9L);
            reviewService.submitReview(dto);
        }
        verify(gateReviewMapper).insert(any(ProjectGateReview.class));
    }
}
