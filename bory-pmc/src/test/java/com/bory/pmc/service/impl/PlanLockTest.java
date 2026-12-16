package com.bory.pmc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.pmc.domain.SchedulePlan;
import com.bory.pmc.domain.ScheduleTask;
import com.bory.pmc.mapper.ScheduleCalendarMapper;
import com.bory.pmc.mapper.SchedulePlanMapper;
import com.bory.pmc.mapper.ScheduleSourceMapper;
import com.bory.pmc.mapper.ScheduleTaskMapper;
import com.bory.pmc.service.IScheduleService.AutoScheduleResult;
import com.bory.mes.production.service.IProductionOrderService;
import com.bory.system.service.IBusinessCodeService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 计划级并发守卫：自动排程与发布必须先锁计划头（selectByIdForUpdate），
 * 同一计划上的并发重排/状态迁移串行化，不再 purge/重建互踩。
 */
@ExtendWith(MockitoExtension.class)
class PlanLockTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScheduleTask.class);
        TableInfoHelper.initTableInfo(assistant, SchedulePlan.class);
    }

    @Mock
    private SchedulePlanMapper planMapper;

    @Mock
    private ScheduleTaskMapper taskMapper;

    @Mock
    private ScheduleCalendarMapper calendarMapper;

    @Mock
    private ScheduleSourceMapper sourceMapper;

    @Mock
    private IProductionOrderService productionOrderService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private ScheduleServiceImpl scheduleService;

    @Test
    void autoScheduleLocksPlanHeaderBeforeRebuild()
    {
        SchedulePlan plan = draftPlan();
        plan.setMpsPlanId(9L);
        when(planMapper.selectByIdForUpdate(1L)).thenReturn(plan);
        when(taskMapper.selectCount(any())).thenReturn(0L);
        when(taskMapper.selectRerunnableMpsLineIds(1L)).thenReturn(List.of());
        when(taskMapper.selectOccupiedMpsLineIds(1L)).thenReturn(List.of());
        when(sourceMapper.selectApprovedMpsLines(eq(9L), any())).thenReturn(List.of());

        AutoScheduleResult result = scheduleService.autoSchedule(1L, null, "op");

        assertNotNull(result);
        assertTrue(result.getRejectedLines().isEmpty());
        verify(planMapper).selectByIdForUpdate(1L);
        verify(planMapper, never()).selectById(any());
        verify(taskMapper, never()).insert(any(ScheduleTask.class));
    }

    @Test
    void publishLocksPlanHeaderAndFlipsDraftToPublished()
    {
        when(planMapper.selectByIdForUpdate(1L)).thenReturn(draftPlan());
        ScheduleTask task = new ScheduleTask();
        task.setId(11L);
        task.setPlanId(1L);
        task.setLineNo(10);
        task.setPlanStartDate(LocalDate.of(2026, 12, 5));
        task.setPlanEndDate(LocalDate.of(2026, 12, 6));
        task.setTaskStatus("PENDING");
        when(taskMapper.selectList(any())).thenReturn(List.of(task));
        ArgumentCaptor<SchedulePlan> captor = ArgumentCaptor.forClass(SchedulePlan.class);

        scheduleService.publishPlan(1L, "op");

        verify(planMapper).selectByIdForUpdate(1L);
        verify(planMapper, never()).selectById(any());
        verify(planMapper).updateById(captor.capture());
        assertEquals("PUBLISHED", captor.getValue().getStatus());
        assertEquals("op", captor.getValue().getPublishedBy());
    }

    private SchedulePlan draftPlan()
    {
        SchedulePlan plan = new SchedulePlan();
        plan.setId(1L);
        plan.setPlanNo("SCH-202612-00001");
        plan.setStatus("DRAFT");
        plan.setHorizonStart(LocalDate.of(2026, 12, 1));
        plan.setHorizonEnd(LocalDate.of(2026, 12, 31));
        return plan;
    }
}
