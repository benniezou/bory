package com.bory.pmc.listener;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.pmc.domain.PmcScheduleTask;
import com.bory.pmc.mapper.PmcScheduleTaskMapper;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * 工单状态事件 → 排程任务状态回写（Q094 / BORY-12-0173）：
 * 监听器用与只读派生聚合同一映射（PmcScheduleExecRules.deriveExecStatus）推进
 * task_status；更新条件锁定 production_order_id 且排除已等值状态（幂等），
 * 字典外 mo_status 与缺关联的事件不回写。
 */
class ProductionOrderTaskStatusListenerTest
{
    private PmcScheduleTaskMapper taskMapper;

    private ProductionOrderTaskStatusListener listener;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                PmcScheduleTask.class);
        taskMapper = mock(PmcScheduleTaskMapper.class);
        listener = new ProductionOrderTaskStatusListener(taskMapper);
    }

    private static ProductionOrderStatusEvent event(Long orderId, String toStatus)
    {
        return new ProductionOrderStatusEvent(orderId, "MO-202612-00001",
                ProductionOrderStatusEvent.EVENT_RELEASE, "ORDERED", toStatus, "tester");
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<PmcScheduleTask> captureUpdate()
    {
        ArgumentCaptor<LambdaUpdateWrapper<PmcScheduleTask>> captor =
                ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
        verify(taskMapper).update(isNull(), captor.capture());
        return captor.getValue();
    }

    @Test
    void releasedWritesBackReleasedWithIdempotentGuard()
    {
        listener.onProductionOrderStatus(event(77L, "RELEASED"));

        LambdaUpdateWrapper<PmcScheduleTask> wrapper = captureUpdate();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("production_order_id ="), sql);
        assertTrue(sql.contains("task_status <>"), sql);
        // SET 子句独立于 WHERE 段（getSqlSegment 只含条件部分）
        String setClause = wrapper.getSqlSet();
        assertTrue(setClause.contains("task_status="), setClause);
        assertTrue(setClause.contains("update_by="), setClause);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(77L),
                wrapper.getParamNameValuePairs().toString());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("RELEASED"),
                wrapper.getParamNameValuePairs().toString());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("tester"),
                wrapper.getParamNameValuePairs().toString());
    }

    @Test
    void firstReportWritesBackInProgress()
    {
        listener.onProductionOrderStatus(event(77L, "IN_PROGRESS"));
        assertTrue(captureUpdate().getParamNameValuePairs().containsValue("IN_PROGRESS"));
    }

    @Test
    void partialCompletedMapsToInProgress()
    {
        // 与派生看板同口径：PARTIAL_COMPLETED 无独立字典值，归入 IN_PROGRESS
        listener.onProductionOrderStatus(event(77L, "PARTIAL_COMPLETED"));
        assertTrue(captureUpdate().getParamNameValuePairs().containsValue("IN_PROGRESS"));
    }

    @Test
    void completedWritesBackCompleted()
    {
        listener.onProductionOrderStatus(event(77L, "COMPLETED"));
        assertTrue(captureUpdate().getParamNameValuePairs().containsValue("COMPLETED"));
    }

    @Test
    void voidedWritesBackCancelled()
    {
        listener.onProductionOrderStatus(event(77L, "CANCELLED"));
        assertTrue(captureUpdate().getParamNameValuePairs().containsValue("CANCELLED"));
    }

    @Test
    void statusOutsideDictionaryWritesNothing()
    {
        listener.onProductionOrderStatus(event(77L, "SOMETHING_ELSE"));
        verifyNoInteractions(taskMapper);
    }

    @Test
    void missingOrderIdOrStatusWritesNothing()
    {
        listener.onProductionOrderStatus(event(null, "RELEASED"));
        listener.onProductionOrderStatus(event(77L, null));
        listener.onProductionOrderStatus(event(77L, " "));
        listener.onProductionOrderStatus(null);
        verify(taskMapper, never()).update(any(), any(LambdaUpdateWrapper.class));
    }
}
