package com.bory.qms.service.impl;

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
import com.bory.qms.domain.QmInspectionOrder;
import com.bory.qms.domain.QmInspectionResult;
import com.bory.qms.domain.QmInspectionTask;
import com.bory.qms.domain.QmInspectionTaskItem;
import com.bory.qms.domain.dto.QmsDtos.OrderSubmitDTO;
import com.bory.qms.mapper.QmInspectionOrderMapper;
import com.bory.qms.mapper.QmInspectionResultMapper;
import com.bory.qms.mapper.QmInspectionTaskItemMapper;
import com.bory.qms.mapper.QmInspectionTaskMapper;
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
        TableInfoHelper.initTableInfo(assistant, QmInspectionOrder.class);
        TableInfoHelper.initTableInfo(assistant, QmInspectionResult.class);
        TableInfoHelper.initTableInfo(assistant, QmInspectionTaskItem.class);
    }

    @Mock
    private QmInspectionOrderMapper orderMapper;

    @Mock
    private QmInspectionTaskMapper taskMapper;

    @Mock
    private QmInspectionTaskItemMapper taskItemMapper;

    @Mock
    private QmInspectionResultMapper resultMapper;

    @Mock
    private IQmsStatusLogService statusLogService;

    @InjectMocks
    private InspectionExecutionServiceImpl inspectionService;

    @Test
    void concurrentSecondSubmitRejectedByConditionalUpdate()
    {
        stubSubmitReads();
        doReturn(0).when(orderMapper).update(any(QmInspectionOrder.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.submit(5L, submitDto(), 88L));

        assertTrue(ex.getMessage().contains("已被他人提交"));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(QmInspectionOrder.class));
    }

    @Test
    void submitGoesThroughConditionalUpdateAndLogsTransition()
    {
        stubSubmitReads();
        ArgumentCaptor<QmInspectionOrder> captor = ArgumentCaptor.forClass(QmInspectionOrder.class);
        doReturn(1).when(orderMapper).update(captor.capture(), any());

        inspectionService.submit(5L, submitDto(), 88L);

        QmInspectionOrder finish = captor.getValue();
        assertEquals(QmsStatus.OrderStatus.SUBMITTED, finish.getOrderStatus());
        assertEquals(QmsStatus.Result.PASS, finish.getOverallResult());
        assertEquals(0, new BigDecimal("10").compareTo(finish.getInspectedQty()));
        assertNotNull(finish.getSubmittedAt());
        verify(statusLogService).log(QmsStatus.BusinessType.INSPECTION_ORDER, 5L,
                QmsStatus.OrderStatus.IN_PROGRESS, QmsStatus.OrderStatus.SUBMITTED, "提交检验，判定：PASS", 88L);
        verify(orderMapper, never()).updateById(any(QmInspectionOrder.class));
    }

    private void stubSubmitReads()
    {
        QmInspectionOrder order = new QmInspectionOrder();
        order.setId(5L);
        order.setTaskId(9L);
        order.setOrderStatus(QmsStatus.OrderStatus.IN_PROGRESS);
        when(orderMapper.selectById(5L)).thenReturn(order);
        when(taskMapper.selectById(9L)).thenReturn(new QmInspectionTask());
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
