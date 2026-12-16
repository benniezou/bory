package com.bory.qms.inspection.service.impl;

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
import com.bory.qms.constant.QualityStatus;
import com.bory.qms.inspection.domain.InspectionDefect;
import com.bory.qms.inspection.domain.InspectionOrder;
import com.bory.qms.inspection.domain.InspectionResult;
import com.bory.qms.inspection.domain.InspectionTask;
import com.bory.qms.inspection.domain.InspectionTaskItem;
import com.bory.qms.inspection.domain.dto.OrderConfirmDTO;
import com.bory.qms.inspection.domain.dto.ReinspectDTO;
import com.bory.qms.inspection.domain.dto.ResultSaveDTO;
import com.bory.qms.masterdata.mapper.DefectCodeMapper;
import com.bory.qms.inspection.mapper.InspectionDefectMapper;
import com.bory.qms.inspection.mapper.InspectionOrderMapper;
import com.bory.qms.inspection.mapper.InspectionResultMapper;
import com.bory.qms.inspection.mapper.InspectionTaskItemMapper;
import com.bory.qms.inspection.mapper.InspectionTaskMapper;
import com.bory.qms.noncon.service.INonconformanceService;
import com.bory.qms.outbox.service.IQualityOutboxService;
import com.bory.qms.statuslog.service.IStatusLogService;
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
        TableInfoHelper.initTableInfo(assistant, InspectionOrder.class);
        TableInfoHelper.initTableInfo(assistant, InspectionTask.class);
        TableInfoHelper.initTableInfo(assistant, InspectionResult.class);
        TableInfoHelper.initTableInfo(assistant, InspectionDefect.class);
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
    private InspectionDefectMapper defectMapper;

    @Mock
    private DefectCodeMapper defectCodeMapper;

    @Mock
    private INonconformanceService nonconformanceService;

    @Mock
    private IStatusLogService statusLogService;

    @Mock
    private IQualityOutboxService outboxService;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private InspectionExecutionServiceImpl inspectionService;

    @Test
    void startLocksTaskRowBeforeCreatingOrder()
    {
        when(taskMapper.selectByIdForUpdate(11L)).thenReturn(task(11L, QualityStatus.TaskStatus.PENDING));
        when(businessCodeService.generate(QualityStatus.CodeRule.ORDER)).thenReturn("QI-202612-0001");
        doAnswer(invocation ->
        {
            InspectionOrder order = invocation.getArgument(0);
            order.setId(77L);
            return 1;
        }).when(orderMapper).insert(any(InspectionOrder.class));

        Long orderId = inspectionService.start(11L, 88L);

        assertEquals(77L, orderId);
        verify(taskMapper).selectByIdForUpdate(11L);
        verify(taskMapper, never()).selectById(any());
        verify(orderMapper, times(1)).insert(any(InspectionOrder.class));
        verify(taskMapper).updateById(any(InspectionTask.class));
    }

    @Test
    void startReturnsExistingActiveOrderWithoutInsert()
    {
        when(taskMapper.selectByIdForUpdate(11L)).thenReturn(task(11L, QualityStatus.TaskStatus.IN_PROGRESS));
        InspectionOrder active = order(55L, 11L, QualityStatus.OrderStatus.IN_PROGRESS);
        when(orderMapper.selectOne(any())).thenReturn(active);

        assertEquals(55L, inspectionService.start(11L, 88L));
        verify(orderMapper, never()).insert(any(InspectionOrder.class));
        verify(taskMapper, never()).updateById(any(InspectionTask.class));
    }

    @Test
    void concurrentSecondConfirmRejectedByConditionalUpdate()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QualityStatus.OrderStatus.SUBMITTED));
        doReturn(0).when(orderMapper).update(any(InspectionOrder.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.confirm(5L, confirmDto(QualityStatus.Result.FAIL), 88L));

        assertTrue(ex.getMessage().contains("已被他人确认"));
        verify(nonconformanceService, never()).createFromInspection(any(), any(), any(), any());
        verify(taskMapper, never()).updateById(any(InspectionTask.class));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
        verify(outboxService, never()).enqueue(any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(InspectionOrder.class));
    }

    @Test
    void confirmSuccessTransitionsOnceAndCreatesSingleNcr()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QualityStatus.OrderStatus.SUBMITTED));
        InspectionTask task = task(9L, QualityStatus.TaskStatus.IN_PROGRESS);
        task.setTaskNo("T-202612-0001");
        when(taskMapper.selectById(9L)).thenReturn(task);
        ArgumentCaptor<InspectionOrder> captor = ArgumentCaptor.forClass(InspectionOrder.class);
        doReturn(1).when(orderMapper).update(captor.capture(), any());

        inspectionService.confirm(5L, confirmDto(QualityStatus.Result.FAIL), 88L);

        InspectionOrder finish = captor.getValue();
        assertEquals(QualityStatus.OrderStatus.CONFIRMED, finish.getOrderStatus());
        assertEquals(QualityStatus.Result.FAIL, finish.getOverallResult());
        assertEquals(88L, finish.getConfirmedBy());
        assertNotNull(finish.getConfirmedAt());
        verify(nonconformanceService).createFromInspection(eq(task), any(InspectionOrder.class), anyString(), eq(88L));
        verify(taskMapper).updateById(any(InspectionTask.class));
        verify(outboxService).enqueue(any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(InspectionOrder.class));
    }

    @Test
    void cancelRejectedWhenSubmittedConcurrently()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QualityStatus.OrderStatus.IN_PROGRESS));
        doReturn(0).when(orderMapper).update(any(InspectionOrder.class), any());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.cancelOrder(5L, "重复取消", 88L));

        assertTrue(ex.getMessage().contains("已被他人处理"));
        verify(taskMapper, never()).updateById(any(InspectionTask.class));
        verify(statusLogService, never()).log(any(), any(), any(), any(), any(), any());
        verify(orderMapper, never()).updateById(any(InspectionOrder.class));
    }

    @Test
    void saveResultsRejectedAfterConcurrentSubmit()
    {
        when(orderMapper.selectById(5L)).thenReturn(order(5L, 9L, QualityStatus.OrderStatus.IN_PROGRESS));
        when(taskItemMapper.selectList(any())).thenReturn(List.of());
        doReturn(0).when(orderMapper).update(any(InspectionOrder.class), any());
        ResultSaveDTO dto = new ResultSaveDTO();
        dto.setOrderId(5L);
        dto.setResults(List.of());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> inspectionService.saveResults(dto, 88L));

        assertTrue(ex.getMessage().contains("结果未保存"));
        verify(orderMapper, never()).updateById(any(InspectionOrder.class));
    }

    @Test
    void reinspectLocksTaskRowBeforeCreatingOrder()
    {
        when(taskMapper.selectByIdForUpdate(11L)).thenReturn(task(11L, QualityStatus.TaskStatus.COMPLETED));
        when(orderMapper.selectCount(any())).thenReturn(0L);
        InspectionOrder last = order(55L, 11L, QualityStatus.OrderStatus.CONFIRMED);
        last.setAttemptNo(1);
        last.setOverallResult(QualityStatus.Result.FAIL);
        when(orderMapper.selectOne(any())).thenReturn(last);
        when(businessCodeService.generate(QualityStatus.CodeRule.ORDER)).thenReturn("QI-202612-0002");
        doAnswer(invocation ->
        {
            InspectionOrder order = invocation.getArgument(0);
            order.setId(78L);
            return 1;
        }).when(orderMapper).insert(any(InspectionOrder.class));
        ReinspectDTO dto = new ReinspectDTO();
        dto.setTaskId(11L);
        dto.setReason("首检不合格复检");

        assertEquals(78L, inspectionService.reinspect(dto, 88L));
        verify(taskMapper).selectByIdForUpdate(11L);
        verify(taskMapper, never()).selectById(any());
    }

    private InspectionTask task(Long id, String taskStatus)
    {
        InspectionTask task = new InspectionTask();
        task.setId(id);
        task.setTaskStatus(taskStatus);
        return task;
    }

    private InspectionOrder order(Long id, Long taskId, String orderStatus)
    {
        InspectionOrder order = new InspectionOrder();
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
