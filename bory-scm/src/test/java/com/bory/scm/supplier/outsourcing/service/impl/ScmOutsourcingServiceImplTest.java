package com.bory.scm.supplier.outsourcing.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingMaterialFeedback;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingOrder;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingProgress;
import com.bory.scm.supplier.outsourcing.domain.ScmOutsourcingTaskRel;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.MaterialFeedbackRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.OrderSyncRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.ProgressCreateRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.ProgressReviewRequest;
import com.bory.scm.supplier.outsourcing.dto.ScmOutsourcingDtos.TaskRelationRequest;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingMaterialFeedbackMapper;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingOrderMapper;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingProgressMapper;
import com.bory.scm.supplier.outsourcing.mapper.ScmOutsourcingTaskRelMapper;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.MaterialFeedbackVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.OrderVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.ProgressVO;
import com.bory.scm.supplier.outsourcing.vo.ScmOutsourcingVOs.TaskRelationVO;

class ScmOutsourcingServiceImplTest
{
    private ScmOutsourcingOrderMapper orderMapper;
    private ScmOutsourcingProgressMapper progressMapper;
    private ScmOutsourcingMaterialFeedbackMapper feedbackMapper;
    private ScmOutsourcingTaskRelMapper taskRelMapper;
    private ScmNumberService numberService;
    private ScmOutsourcingServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmOutsourcingOrder.class);
        initTableInfo(ScmOutsourcingProgress.class);
        initTableInfo(ScmOutsourcingMaterialFeedback.class);
        initTableInfo(ScmOutsourcingTaskRel.class);
        orderMapper = mock(ScmOutsourcingOrderMapper.class);
        progressMapper = mock(ScmOutsourcingProgressMapper.class);
        feedbackMapper = mock(ScmOutsourcingMaterialFeedbackMapper.class);
        taskRelMapper = mock(ScmOutsourcingTaskRelMapper.class);
        numberService = mock(ScmNumberService.class);
        when(orderMapper.insert(any(ScmOutsourcingOrder.class))).thenReturn(1);
        when(orderMapper.updateById(any(ScmOutsourcingOrder.class))).thenReturn(1);
        when(progressMapper.insert(any(ScmOutsourcingProgress.class))).thenReturn(1);
        when(progressMapper.updateById(any(ScmOutsourcingProgress.class))).thenReturn(1);
        when(feedbackMapper.insert(any(ScmOutsourcingMaterialFeedback.class))).thenReturn(1);
        when(taskRelMapper.insert(any(ScmOutsourcingTaskRel.class))).thenReturn(1);
        when(numberService.next(eq("SCM_OUTSOURCING_ORDER"), anyLong()))
                .thenReturn("SCM-OO-202612-000001");
        when(numberService.next(eq("SCM_OUTSOURCING_PROGRESS"), anyLong()))
                .thenReturn("SCM-OP-202612-000001");
        when(numberService.next(eq("SCM_OUTSOURCING_MATERIAL_FEEDBACK"), anyLong()))
                .thenReturn("SCM-OF-202612-000001");
        service = new ScmOutsourcingServiceImpl(orderMapper, progressMapper, feedbackMapper,
                taskRelMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static OrderSyncRequest orderRequest(String version, String qty)
    {
        return new OrderSyncRequest("PUR", "PO-1", "PUR-PO-001", "LINE-1", version, 10L,
                420L, 430L, 300L, "PROCESSING", new BigDecimal(qty), new BigDecimal("5"),
                LocalDateTime.of(2026, 12, 20, 8, 0),
                LocalDateTime.of(2026, 12, 30, 18, 0));
    }

    private static ScmOutsourcingOrder order(Long id)
    {
        ScmOutsourcingOrder order = new ScmOutsourcingOrder();
        order.setId(id);
        order.setOutsourcingCode("SCM-OO-202612-000001");
        order.setSourceSystem("PUR");
        order.setSourceOrderId("PO-1");
        order.setSourceOrderCode("PUR-PO-001");
        order.setSourceOrderLineId("LINE-1");
        order.setSourceVersion("1");
        order.setSupplierId(10L);
        order.setOutsourcingType("PROCESSING");
        order.setPlannedQuantity(new BigDecimal("100"));
        order.setCompletedQuantitySnapshot(new BigDecimal("30"));
        order.setCollaborationStatus("IN_PROGRESS");
        order.setCreatedAt(LocalDateTime.of(2026, 12, 20, 8, 0));
        return order;
    }

    @Test
    void syncOrderIsLineGranularAndRejectsStaleVersion()
    {
        when(orderMapper.selectBySourceLine("PUR", "PO-1", "LINE-1")).thenReturn(null);

        OrderVO created = service.syncOrder(orderRequest("1", "100"));

        assertEquals("SCM-OO-202612-000001", created.outsourcingCode());
        assertEquals("WAITING_CONFIRMATION", created.collaborationStatus());
        assertEquals("LINE-1", created.sourceOrderLineId());
        assertEquals(0, new BigDecimal("100").compareTo(created.plannedQuantity()));
        assertEquals(0, BigDecimal.ZERO.compareTo(created.completedQuantitySnapshot()));
        verify(orderMapper).insert(any(ScmOutsourcingOrder.class));

        ScmOutsourcingOrder existing = order(700L);
        when(orderMapper.selectBySourceLine("PUR", "PO-1", "LINE-1")).thenReturn(existing);
        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.syncOrder(orderRequest("0.9", "90")));
        assertEquals("来源订单版本不是最新版本，拒绝旧版本覆盖", stale.getMessage());

        OrderVO updated = service.syncOrder(orderRequest("2", "120"));
        assertEquals("2", updated.sourceVersion());
        assertEquals(0, new BigDecimal("120").compareTo(updated.plannedQuantity()));
        assertEquals("IN_PROGRESS", updated.collaborationStatus());
        assertEquals(0, new BigDecimal("5").compareTo(updated.completedQuantitySnapshot()));
        verify(orderMapper, times(1)).insert(any(ScmOutsourcingOrder.class));
        verify(orderMapper).updateById(existing);
    }

    @Test
    void progressKeepsMultipleRoundsIsIdempotentAndReviewDoesNotOverwriteMesQuantity()
    {
        ScmOutsourcingOrder order = order(700L);
        when(orderMapper.selectById(700L)).thenReturn(order);
        when(progressMapper.selectBySourceRequest(700L, "REQ-P1")).thenReturn(null);
        when(progressMapper.selectMaxRound(700L)).thenReturn(0);
        AtomicReference<ScmOutsourcingProgress> saved = new AtomicReference<>();
        when(progressMapper.insert(any(ScmOutsourcingProgress.class))).thenAnswer(inv -> {
            saved.set(inv.getArgument(0));
            return 1;
        });

        ProgressCreateRequest first = new ProgressCreateRequest("REQ-P1", "PROCESSING",
                new BigDecimal("100"), new BigDecimal("20"), new BigDecimal("20"),
                LocalDateTime.of(2026, 12, 29, 18, 0), null, "生产进行中", 0, null,
                "SUPPLIER", "SUP-1", LocalDateTime.of(2026, 12, 21, 10, 0));
        ProgressVO created = service.submitProgress(700L, first);

        assertEquals("SCM-OP-202612-000001", created.progressCode());
        assertEquals(1, created.progressRound());
        assertEquals("PROCESSING", created.progressStage());
        assertEquals("SUBMITTED", created.reviewStatus());
        assertEquals(10L, created.supplierId());
        assertEquals(LocalDateTime.of(2026, 12, 21, 10, 0), order.getLastProgressAt());
        verify(progressMapper, times(1)).insert(any(ScmOutsourcingProgress.class));

        when(progressMapper.selectBySourceRequest(700L, "REQ-P1")).thenReturn(saved.get());
        ProgressVO replay = service.submitProgress(700L, first);
        assertEquals(created.id(), replay.id());
        verify(progressMapper, times(1)).insert(any(ScmOutsourcingProgress.class));

        when(progressMapper.selectBySourceRequest(700L, "REQ-P2")).thenReturn(null);
        when(progressMapper.selectMaxRound(700L)).thenReturn(1);
        ProgressCreateRequest second = new ProgressCreateRequest("REQ-P2", "QUALITY_CHECK",
                new BigDecimal("100"), new BigDecimal("60"), new BigDecimal("40"),
                LocalDateTime.of(2026, 12, 28, 18, 0), null, "已完成热处理待检", 0, null,
                "SUPPLIER", "SUP-1", LocalDateTime.of(2026, 12, 22, 10, 0));
        ProgressVO roundTwo = service.submitProgress(700L, second);
        assertEquals(2, roundTwo.progressRound());
        verify(progressMapper, times(2)).insert(any(ScmOutsourcingProgress.class));

        ProgressCreateRequest invalid = new ProgressCreateRequest("REQ-P3", "PROCESSING",
                new BigDecimal("100"), null, new BigDecimal("-1"), null, null, null, 0, null,
                "SUPPLIER", "SUP-1", LocalDateTime.of(2026, 12, 22, 11, 0));
        assertThrows(ServiceException.class, () -> service.submitProgress(700L, invalid));

        ScmOutsourcingProgress stored = saved.get();
        stored.setId(800L);
        when(progressMapper.selectByIdForUpdate(800L)).thenReturn(stored);
        ProgressVO reviewed = service.reviewProgress(800L,
                new ProgressReviewRequest("ACCEPTED", "进度属实"), 9L);
        assertEquals("ACCEPTED", reviewed.reviewStatus());
        assertEquals(9L, reviewed.reviewedBy());
        assertNotNull(reviewed.reviewedAt());
        assertEquals(0, new BigDecimal("30").compareTo(order.getCompletedQuantitySnapshot()));

        ServiceException repeat = assertThrows(ServiceException.class,
                () -> service.reviewProgress(800L,
                        new ProgressReviewRequest("REJECTED", "重复审核"), 9L));
        assertEquals("进度反馈已处理，不能重复审核", repeat.getMessage());
    }

    @Test
    void materialFeedbackIsIdempotentBySourceEventAndDoesNotUpdateInventoryOrOrder()
    {
        when(orderMapper.selectById(700L)).thenReturn(order(700L));
        when(feedbackMapper.selectBySourceEvent("WMS", "EVT-1")).thenReturn(null);
        AtomicReference<ScmOutsourcingMaterialFeedback> saved = new AtomicReference<>();
        when(feedbackMapper.insert(any(ScmOutsourcingMaterialFeedback.class)))
                .thenAnswer(inv -> {
                    saved.set(inv.getArgument(0));
                    return 1;
                });

        MaterialFeedbackRequest first = new MaterialFeedbackRequest(700L, 10L, 300L,
                "MAT-001", "MATERIAL_RECEIPT", "WMS", "EVT-1", "DOC-1", "TX-1", "LOT-1",
                new BigDecimal("5"), "PCS", LocalDateTime.of(2026, 12, 21, 9, 0), "SUPPLIER",
                "SUP-1");
        MaterialFeedbackVO created = service.recordMaterialFeedback(first);

        assertEquals("SCM-OF-202612-000001", created.feedbackCode());
        assertEquals("SUBMITTED", created.feedbackStatus());
        assertEquals(0, new BigDecimal("5").compareTo(created.feedbackQuantity()));
        assertNotNull(created.feedbackSnapshot());
        verify(feedbackMapper, times(1)).insert(any(ScmOutsourcingMaterialFeedback.class));
        verify(orderMapper, never()).updateById(any(ScmOutsourcingOrder.class));

        when(feedbackMapper.selectBySourceEvent("WMS", "EVT-1")).thenReturn(saved.get());
        MaterialFeedbackVO replay = service.recordMaterialFeedback(first);
        assertEquals(created.id(), replay.id());
        verify(feedbackMapper, times(1)).insert(any(ScmOutsourcingMaterialFeedback.class));

        when(feedbackMapper.selectBySourceEvent("WMS", "EVT-2")).thenReturn(null);
        MaterialFeedbackRequest second = new MaterialFeedbackRequest(700L, 10L, 300L,
                "MAT-001", "FINISHED_RECEIPT", "WMS", "EVT-2", "DOC-2", "TX-2", "LOT-2",
                new BigDecimal("3"), "PCS", LocalDateTime.of(2026, 12, 22, 9, 0), "SUPPLIER",
                "SUP-1");
        service.recordMaterialFeedback(second);
        verify(feedbackMapper, times(2)).insert(any(ScmOutsourcingMaterialFeedback.class));
        verify(orderMapper, never()).updateById(any(ScmOutsourcingOrder.class));

        MaterialFeedbackRequest wrongSupplier = new MaterialFeedbackRequest(700L, 99L, 300L,
                "MAT-001", "MATERIAL_RECEIPT", "WMS", "EVT-3", null, null, null,
                new BigDecimal("1"), "PCS", LocalDateTime.of(2026, 12, 22, 9, 0), "SUPPLIER",
                "SUP-1");
        ServiceException mismatch = assertThrows(ServiceException.class,
                () -> service.recordMaterialFeedback(wrongSupplier));
        assertEquals("供应商与委外协同订单不匹配", mismatch.getMessage());
    }

    @Test
    void taskRelationAllowsMultipleTasksAndMultipleOrdersButRejectsDuplicatePair()
    {
        when(orderMapper.selectById(700L)).thenReturn(order(700L));
        ScmOutsourcingOrder other = order(701L);
        other.setSourceOrderLineId("LINE-2");
        when(orderMapper.selectById(701L)).thenReturn(other);
        when(taskRelMapper.selectByOrderAndTask(700L, "TASK-1")).thenReturn(null);

        TaskRelationRequest firstReq = new TaskRelationRequest("MES", "TASK-1", "MT-001",
                "1", "PRIMARY", new BigDecimal("50"));
        TaskRelationVO first = service.relateMesTask(700L, firstReq);
        assertEquals("MES", first.sourceSystem());
        assertEquals("TASK-1", first.mesTaskId());
        assertEquals("ACTIVE", first.relationStatus());
        assertEquals(0, new BigDecimal("50").compareTo(first.relatedQuantity()));
        verify(taskRelMapper, times(1)).insert(any(ScmOutsourcingTaskRel.class));

        when(taskRelMapper.selectByOrderAndTask(700L, "TASK-2")).thenReturn(null);
        service.relateMesTask(700L, new TaskRelationRequest(null, "TASK-2", "MT-002",
                "1", "SPLIT", new BigDecimal("40")));
        verify(taskRelMapper, times(2)).insert(any(ScmOutsourcingTaskRel.class));

        when(taskRelMapper.selectByOrderAndTask(701L, "TASK-1")).thenReturn(null);
        service.relateMesTask(701L, firstReq);
        verify(taskRelMapper, times(3)).insert(any(ScmOutsourcingTaskRel.class));

        ScmOutsourcingTaskRel existing = new ScmOutsourcingTaskRel();
        existing.setId(900L);
        existing.setOutsourcingOrderId(700L);
        existing.setMesTaskId("TASK-1");
        when(taskRelMapper.selectByOrderAndTask(700L, "TASK-1")).thenReturn(existing);
        ServiceException duplicate = assertThrows(ServiceException.class,
                () -> service.relateMesTask(700L, firstReq));
        assertEquals("MES任务关联已存在", duplicate.getMessage());

        ServiceException missing = assertThrows(ServiceException.class,
                () -> service.relateMesTask(700L, new TaskRelationRequest("MES", " ",
                        null, null, "PRIMARY", null)));
        assertEquals("MES任务ID不能为空", missing.getMessage());
    }
}
