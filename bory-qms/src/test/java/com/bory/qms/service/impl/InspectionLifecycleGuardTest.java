package com.bory.qms.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmInspectionDefect;
import com.bory.qms.domain.QmInspectionOrder;
import com.bory.qms.domain.QmInspectionResult;
import com.bory.qms.domain.QmInspectionTask;
import com.bory.qms.domain.QmInspectionTaskItem;
import com.bory.qms.domain.dto.QmsDtos.OrderConfirmDTO;
import com.bory.qms.domain.dto.QmsDtos.ReinspectDTO;
import com.bory.qms.domain.dto.QmsDtos.ResultSaveDTO;
import com.bory.qms.mapper.QmDefectCodeMapper;
import com.bory.qms.mapper.QmInspectionDefectMapper;
import com.bory.qms.mapper.QmInspectionOrderMapper;
import com.bory.qms.mapper.QmInspectionResultMapper;
import com.bory.qms.mapper.QmInspectionTaskItemMapper;
import com.bory.qms.mapper.QmInspectionTaskMapper;
import com.bory.qms.service.INonconformanceService;
import com.bory.qms.service.IPatrolSchedulerService;
import com.bory.qms.service.IQualityOutboxService;
import com.bory.qms.service.IQmsStatusLogService;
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
 * 检验执行单生命周期并发守卫：
 * <ul>
 * <li>start/reinspect 先锁任务行（selectByIdForUpdate）再建单，并发「开始」不得双开执行单；</li>
 * <li>confirm 条件更新 SUBMITTED→CONFIRMED，后到者 0 行抛错，不得双生 NCR/双份日志与事件；</li>
 * <li>cancelOrder 条件更新 IN_PROGRESS→CANCELLED，不得取消已被提交的单子；</li>
 * <li>saveResults 条件更新，不得用旧快照把已提交订单回写成 IN_PROGRESS。</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class InspectionLifecycleGuardTest
{
    @BeforeAll
    static void initTableInfo()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, QmInspectionOrder.class);
        TableInfoHelper.initTableInfo(assistant, QmInspectionTask.class);
        TableInfoHelper.initTableInfo(assistant, QmInspectionResult.class);
        TableInfoHelper.initTableInfo(assistant, QmInspectionDefect.class);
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
    private QmInspectionDefectMapper defectMapper;

    @Mock
    private QmDefectCodeMapper defectCodeMapper;

    @Mock
    private INonconformanceService nonconformanceService;

    @Mock
    private IQmsStatusLogService statusLogService;

    @Mock
    private IPatrolSchedulerService patrolSchedulerService;

    @Mock
    private IQualityOutboxService outboxService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private InspectionExecutionServiceImpl inspectionService;

    @Test
    void startLocksTaskRowBeforeCreatingOrder()
    {
        when(taskMapper.selectByIdForUpdate(11L)).thenReturn(task(11L, QmsStatus.TaskStatus.PENDING));
        when(businessCodeService.generate(QmsStatus.CodeRule.ORDER)).thenReturn("QI-202612-0001");
        doAnswer(invocation ->
        {
            QmInspectionOrder order = invocation.getArgument(0);
            order.setId(77L);
            return 1;
        }).when(orderMapper).insert(any(QmInspectionOrder.class));

        Long orderId = inspectionService.start(11L, 88L);

        assertEquals(77L, orderId);
        verify(taskMapper).selectByIdForUpdate(11L);
        verify(taskMapper, never()).selectById(any());
        verify(orderMapper, times(1)).insert(any(QmInspectionOrder.class));
        verify(taskMapper).updateById(any(QmInspectionTask.class));
    }

    @Test
    void startReturnsExistingActiveOrderWithoutInsert()
    {
        when(taskMapper.selectByIdForUpdate(11L)).thenReturn(task(11L, QmsStatus.TaskStatus.IN_PROGRESS));
        QmInspectionOrder active = order(55L, 11L, QmsStatus.OrderStatus.IN_PROGRESS);
        when(orderMapper.selectOne(any())).thenReturn(active);

        assertEquals(55L, inspectionService.start(11L, 88L));
        verify(orderMapper, never()).insert(any(QmInspectionOrder.class));
        verify(taskMapper, never()).updateById(any(QmInspectionTask.class));
    }

    @Test
    void concurrentSecondConfirmRejectedByConditionalUpdate()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QmsStatus.OrderStatus.SUBMITTED));
        doReturn(0).when(orderMapper).update(any(QmInspectionOrder.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.confirm(5L, confirmDto(QmsStatus.Result.FAIL), 88L));

        assertTrue(ex.getMessage().contains("已被他人确认"));
        verify(nonconformanceService, never()).createFromInspection(any(), any(), any(), any());
        verify(taskMapper, never()).updateById(any(QmInspectionTask.class));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
        verify(outboxService, never()).enqueue(any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(QmInspectionOrder.class));
    }

    @Test
    void confirmSuccessTransitionsOnceAndCreatesSingleNcr()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QmsStatus.OrderStatus.SUBMITTED));
        QmInspectionTask task = task(9L, QmsStatus.TaskStatus.IN_PROGRESS);
        task.setTaskNo("T-202612-0001");
        when(taskMapper.selectById(9L)).thenReturn(task);
        ArgumentCaptor<QmInspectionOrder> captor = ArgumentCaptor.forClass(QmInspectionOrder.class);
        doReturn(1).when(orderMapper).update(captor.capture(), any());

        inspectionService.confirm(5L, confirmDto(QmsStatus.Result.FAIL), 88L);

        QmInspectionOrder finish = captor.getValue();
        assertEquals(QmsStatus.OrderStatus.CONFIRMED, finish.getOrderStatus());
        assertEquals(QmsStatus.Result.FAIL, finish.getOverallResult());
        assertEquals(88L, finish.getConfirmedBy());
        assertNotNull(finish.getConfirmedAt());
        verify(nonconformanceService).createFromInspection(eq(task), any(QmInspectionOrder.class), anyString(), eq(88L));
        verify(taskMapper).updateById(any(QmInspectionTask.class));
        verify(outboxService).enqueue(any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(QmInspectionOrder.class));
    }

    @Test
    void cancelRejectedWhenSubmittedConcurrently()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QmsStatus.OrderStatus.IN_PROGRESS));
        doReturn(0).when(orderMapper).update(any(QmInspectionOrder.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.cancelOrder(5L, "重复取消", 88L));

        assertTrue(ex.getMessage().contains("已被他人处理"));
        verify(taskMapper, never()).updateById(any(QmInspectionTask.class));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(QmInspectionOrder.class));
    }

    @Test
    void saveResultsRejectedAfterConcurrentSubmit()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QmsStatus.OrderStatus.IN_PROGRESS));
        when(taskItemMapper.selectList(any())).thenReturn(List.of());
        doReturn(0).when(orderMapper).update(any(QmInspectionOrder.class), any());
        ResultSaveDTO dto = new ResultSaveDTO();
        dto.setOrderId(5L);
        dto.setResults(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.saveResults(dto, 88L));

        assertTrue(ex.getMessage().contains("结果未保存"));
        verify(orderMapper, never()).updateById(any(QmInspectionOrder.class));
    }

    @Test
    void reinspectLocksTaskRowBeforeCreatingOrder()
    {
        when(taskMapper.selectByIdForUpdate(11L)).thenReturn(task(11L, QmsStatus.TaskStatus.COMPLETED));
        when(orderMapper.selectCount(any())).thenReturn(0L);
        QmInspectionOrder last = order(55L, 11L, QmsStatus.OrderStatus.CONFIRMED);
        last.setAttemptNo(1);
        last.setOverallResult(QmsStatus.Result.FAIL);
        when(orderMapper.selectOne(any())).thenReturn(last);
        when(businessCodeService.generate(QmsStatus.CodeRule.ORDER)).thenReturn("QI-202612-0002");
        doAnswer(invocation ->
        {
            QmInspectionOrder order = invocation.getArgument(0);
            order.setId(78L);
            return 1;
        }).when(orderMapper).insert(any(QmInspectionOrder.class));
        ReinspectDTO dto = new ReinspectDTO();
        dto.setTaskId(11L);
        dto.setReason("首检不合格复检");

        assertEquals(78L, inspectionService.reinspect(dto, 88L));
        verify(taskMapper).selectByIdForUpdate(11L);
        verify(taskMapper, never()).selectById(any());
    }

    private QmInspectionTask task(Long id, String taskStatus)
    {
        QmInspectionTask task = new QmInspectionTask();
        task.setId(id);
        task.setTaskStatus(taskStatus);
        return task;
    }

    private QmInspectionOrder order(Long id, Long taskId, String orderStatus)
    {
        QmInspectionOrder order = new QmInspectionOrder();
        order.setId(id);
        order.setTaskId(taskId);
        order.setOrderStatus(orderStatus);
        return order;
    }

    private OrderConfirmDTO confirmDto(String result)
    {
        OrderConfirmDTO dto = new OrderConfirmDTO();
        dto.setResult(result);
        return dto;
    }
}
