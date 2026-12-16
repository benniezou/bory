package com.bory.qms.Inspection.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.Inspection.domain.InspectionOrder;
import com.bory.qms.Inspection.domain.InspectionResult;
import com.bory.qms.Inspection.domain.InspectionTask;
import com.bory.qms.Inspection.domain.InspectionTaskItem;
import com.bory.qms.domain.dto.QmsDtos.OrderSubmitDTO;
import com.bory.qms.Inspection.mapper.InspectionOrderMapper;
import com.bory.qms.Inspection.mapper.InspectionResultMapper;
import com.bory.qms.Inspection.mapper.InspectionTaskItemMapper;
import com.bory.qms.Inspection.mapper.InspectionTaskMapper;
import com.bory.qms.service.IQmsStatusLogService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 检验单提交并发守卫：状态迁移走条件更新（WHERE order_status=IN_PROGRESS），
 * 并发双提交只有一次能命中，后到者影响行数为 0 抛错并整体回滚，杜绝双份结论与状态日志。
 */
@ExtendWith(MockitoExtension.class)
class InspectionSubmitGuardTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, InspectionOrder.class);
        TableInfoHelper.initTableInfo(assistant, InspectionResult.class);
        TableInfoHelper.initTableInfo(assistant, InspectionTaskItem.class);
    }

    @Mock
    private InspectionOrderMapper orderMapper;

    @Mock
    private InspectionTaskMapper taskMapper;

    @Mock
    private InspectionTaskItemMapper taskItemMapper;

    @Mock
    private InspectionResultMapper resultMapper;

    @Mock
    private IQmsStatusLogService statusLogService;

    @InjectMocks
    private InspectionExecutionServiceImpl inspectionService;

    @Test
    void concurrentSecondSubmitRejectedByConditionalUpdate()
    {
        stubSubmitReads();
        doReturn(0).when(orderMapper).update(any(InspectionOrder.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.submit(5L, submitDto(), 88L));

        assertTrue(ex.getMessage().contains("已被他人提交"));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(InspectionOrder.class));
    }

    @Test
    void submitGoesThroughConditionalUpdateAndLogsTransition()
    {
        stubSubmitReads();
        ArgumentCaptor<InspectionOrder> captor = ArgumentCaptor.forClass(InspectionOrder.class);
        doReturn(1).when(orderMapper).update(captor.capture(), any());

        inspectionService.submit(5L, submitDto(), 88L);

        InspectionOrder finish = captor.getValue();
        assertEquals(QmsStatus.OrderStatus.SUBMITTED, finish.getOrderStatus());
        assertEquals(QmsStatus.Result.PASS, finish.getOverallResult());
        assertEquals(0, new BigDecimal("10").compareTo(finish.getInspectedQty()));
        assertNotNull(finish.getSubmittedAt());
        verify(statusLogService).log(QmsStatus.BusinessType.INSPECTION_ORDER, 5L,
                QmsStatus.OrderStatus.IN_PROGRESS, QmsStatus.OrderStatus.SUBMITTED, "提交检验，判定：PASS", 88L);
        verify(orderMapper, never()).updateById(any(InspectionOrder.class));
    }

    private void stubSubmitReads()
    {
        InspectionOrder order = new InspectionOrder();
        order.setId(5L);
        order.setTaskId(9L);
        order.setOrderStatus(QmsStatus.OrderStatus.IN_PROGRESS);
        when(orderMapper.selectById(5L)).thenReturn(order);
        when(taskMapper.selectById(9L)).thenReturn(new InspectionTask());
        when(taskItemMapper.selectList(any())).thenReturn(List.of());
        when(resultMapper.selectList(any())).thenReturn(List.of());
    }

    private OrderSubmitDTO submitDto()
    {
        OrderSubmitDTO dto = new OrderSubmitDTO();
        dto.setInspectedQty(new BigDecimal("10"));
        dto.setPassQty(new BigDecimal("10"));
        dto.setFailQty(BigDecimal.ZERO);
        return dto;
    }
}
