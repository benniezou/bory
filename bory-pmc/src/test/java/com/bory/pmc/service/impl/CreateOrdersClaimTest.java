package com.bory.pmc.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.pmc.domain.SchedulePlan;
import com.bory.pmc.domain.ScheduleTask;
import com.bory.pmc.mapper.SchedulePlanMapper;
import com.bory.pmc.mapper.ScheduleTaskMapper;
import com.bory.pmc.service.IScheduleService.CreateOrderResult;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.service.IProductionOrderService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 排程建单并发抢占：WHERE task_status=PENDING AND production_order_id IS NULL 条件更新，
 * 并发下后到者影响行数为 0 抛错回滚（本事务内刚建的工单随回滚），同一排程任务不双生 MO。
 */
@ExtendWith(MockitoExtension.class)
class CreateOrdersClaimTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ScheduleTask.class);
    }

    @Mock
    private SchedulePlanMapper planMapper;

    @Mock
    private ScheduleTaskMapper taskMapper;

    @Mock
    private IProductionOrderService productionOrderService;

    @InjectMocks
    private ScheduleServiceImpl scheduleService;

    @Test
    void concurrentSecondClaimRollsBackWithConflict()
    {
        stubReads();
        doReturn(0).when(taskMapper).update(any(ScheduleTask.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> scheduleService.createOrders(1L, null, "op"));

        assertTrue(ex.getMessage().contains("已被他人建单"));
        verify(taskMapper, never()).updateById(any(ScheduleTask.class));
    }

    @Test
    void claimGoesThroughConditionalUpdateAndRecordsMo()
    {
        stubReads();
        ArgumentCaptor<ScheduleTask> captor = ArgumentCaptor.forClass(ScheduleTask.class);
        doReturn(1).when(taskMapper).update(captor.capture(), any());

        CreateOrderResult result = scheduleService.createOrders(1L, null, "op");

        assertEquals(1, result.getCreatedCount());
        assertEquals(List.of("MO-202612-0001"), result.getMoNos());
        ScheduleTask claim = captor.getValue();
        assertEquals("ORDERED", claim.getTaskStatus());
        assertEquals(99L, claim.getProductionOrderId());
        assertEquals("MO-202612-0001", claim.getProductionOrderNo());
        assertEquals("op", claim.getUpdateBy());
        verify(taskMapper, never()).updateById(any(ScheduleTask.class));
    }

    private void stubReads()
    {
        SchedulePlan plan = new SchedulePlan();
        plan.setId(1L);
        plan.setPlanNo("SCH-202612-00001");
        plan.setStatus("PUBLISHED");
        when(planMapper.selectById(1L)).thenReturn(plan);

        ScheduleTask task = new ScheduleTask();
        task.setId(11L);
        task.setPlanId(1L);
        task.setLineNo(10);
        task.setMaterialId(21L);
        task.setScheduleQty(new BigDecimal("5"));
        task.setPlanStartDate(LocalDate.of(2026, 12, 14));
        task.setPlanEndDate(LocalDate.of(2026, 12, 15));
        task.setPriority(5);
        task.setWorkshopSiteId(3L);
        task.setTaskStatus("PENDING");
        when(taskMapper.selectList(any())).thenReturn(List.of(task));

        doAnswer(invocation -> {
            ProductionOrder mo = invocation.getArgument(0);
            mo.setMoNo("MO-202612-0001");
            return 99L;
        }).when(productionOrderService).createMo(any(), any());
    }
}
