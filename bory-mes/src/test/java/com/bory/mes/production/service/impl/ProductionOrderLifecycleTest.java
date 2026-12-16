package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.service.IInventoryAllocationService;
import com.bory.inventory.service.IInventoryReservationService;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.mapper.MrpPurchaseSuggestionMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import com.bory.qms.constant.QmsStatus;
import com.bory.qms.domain.QmQualityHold;
import com.bory.qms.service.IQualityHoldService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 生产工单生命周期（Q096 / BORY-12-0175）：暂停 / 恢复 / 关闭。
 * <p>
 * 锁定口径：暂停仅 RELEASED/IN_PROGRESS/PARTIAL_COMPLETED 且不动物理账面；
 * 恢复按「已完工 → 已开工 → 未开工」推导目标状态；关闭前必须依次通过
 * 未完结报工 / 质量冻结（HELD、PARTIAL_RELEASE）/ 在途采购建议三道守卫，
 * 通过后释放残留预占、齐套状态收敛为已释放，DRAFT/CANCELLED 拒绝关闭。
 * </p>
 */
class ProductionOrderLifecycleTest
{
    private ProductionOrderMapper moMapper;

    private ProductionWorkReportMapper reportMapper;

    private ProductionOrderMaterialMapper moMaterialMapper;

    private MrpPurchaseSuggestionMapper suggestionMapper;

    private IInventoryAllocationService allocationService;

    private IInventoryReservationService reservationService;

    private ProductionOrderStateLogWriter stateLogWriter;

    private ApplicationEventPublisher eventPublisher;

    private IQualityHoldService qualityHoldService;

    private MaterialInfoFiller materialInfoFiller;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        // 守卫内的 LambdaQueryWrapper 依赖已注册的表元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProductionWorkReport.class);
        TableInfoHelper.initTableInfo(assistant, ProductionOrderMaterial.class);
        TableInfoHelper.initTableInfo(assistant, MrpPurchaseSuggestion.class);
        moMapper = mock(ProductionOrderMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
        moMaterialMapper = mock(ProductionOrderMaterialMapper.class);
        suggestionMapper = mock(MrpPurchaseSuggestionMapper.class);
        allocationService = mock(IInventoryAllocationService.class);
        reservationService = mock(IInventoryReservationService.class);
        stateLogWriter = mock(ProductionOrderStateLogWriter.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        qualityHoldService = mock(IQualityHoldService.class);
        materialInfoFiller = materialInfoFiller("0");
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "reportMapper", reportMapper);
        inject(service, "moMaterialMapper", moMaterialMapper);
        inject(service, "suggestionMapper", suggestionMapper);
        inject(service, "allocationService", allocationService);
        inject(service, "reservationService", reservationService);
        inject(service, "stateLogWriter", stateLogWriter);
        inject(service, "eventPublisher", eventPublisher);
        inject(service, "qualityHoldService", qualityHoldService);
        inject(service, "materialInfoFiller", materialInfoFiller);
    }

    private static MaterialInfoFiller materialInfoFiller(String isBatch)
    {
        MaterialInfoFiller filler = mock(MaterialInfoFiller.class);
        Material product = new Material();
        product.setId(900L);
        product.setMaterialCode("FG-001");
        product.setIsBatch(isBatch);
        when(filler.loadMaterials(anyList())).thenReturn(Map.of(900L, product));
        return filler;
    }

    private static void inject(Object target, String field, Object value)
    {
        try
        {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private static ProductionOrder mo(String status)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setMoStatus(status);
        mo.setPlanQty(new BigDecimal("10"));
        mo.setCompletedQty(BigDecimal.ZERO);
        mo.setProductId(900L);
        mo.setMaterialReserveStatus("RESERVED");
        return mo;
    }

    private static ProductionWorkReport report(String qualified)
    {
        ProductionWorkReport row = new ProductionWorkReport();
        row.setMoId(1L);
        row.setQualifiedQty(new BigDecimal(qualified));
        row.setScrapQty(BigDecimal.ZERO);
        return row;
    }

    /** 冻结桩：指定状态命中一条记录，其余状态为空页 */
    private void stubHolds(String blockingStatus)
    {
        when(qualityHoldService.selectPage(any(), any())).thenAnswer(invocation -> {
            Page<QmQualityHold> page = new Page<>(1, 1);
            QmQualityHold query = invocation.getArgument(1);
            if (blockingStatus != null && blockingStatus.equals(query.getHoldStatus()))
            {
                QmQualityHold hold = new QmQualityHold();
                hold.setId(31L);
                hold.setHoldStatus(blockingStatus);
                page.setRecords(List.of(hold));
            }
            else
            {
                page.setRecords(List.of());
            }
            return page;
        });
    }

    private ProductionOrderStatusEvent publishedEvent()
    {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        return (ProductionOrderStatusEvent) captor.getValue();
    }

    private ProductionOrder updatedOrder()
    {
        ArgumentCaptor<ProductionOrder> captor = ArgumentCaptor.forClass(ProductionOrder.class);
        verify(moMapper).updateById(captor.capture());
        return captor.getValue();
    }

    private String capturedLogEvent()
    {
        ArgumentCaptor<String> event = ArgumentCaptor.forClass(String.class);
        verify(stateLogWriter).write(any(), event.capture(), any(), any(), any(), any(), any(), any(), any(), any());
        return event.getValue();
    }

    private String capturedLogPayload()
    {
        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(stateLogWriter).write(any(), any(), any(), any(), any(), any(), any(), any(), payload.capture(), any());
        return payload.getValue();
    }

    // ---------- 暂停 ----------

    private void assertPauseAllowed(String fromStatus)
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo(fromStatus));

        service.pauseMo(1L, "设备故障换线", "tester");

        assertEquals("PAUSED", updatedOrder().getMoStatus());
        assertEquals(ProductionOrderStateLogWriter.EVENT_PAUSE, capturedLogEvent());
        assertTrue(capturedLogPayload().contains("\"reason\":\"设备故障换线\""), capturedLogPayload());
        ProductionOrderStatusEvent event = publishedEvent();
        assertEquals(ProductionOrderStatusEvent.EVENT_PAUSE, event.getEventCode());
        assertEquals(fromStatus, event.getFromMoStatus());
        assertEquals("PAUSED", event.getToMoStatus());
        assertEquals(1L, event.getProductionOrderId().longValue());
    }

    @Test
    void pauseAllowsReleasedOrder()
    {
        assertPauseAllowed("RELEASED");
    }

    @Test
    void pauseAllowsInProgressOrder()
    {
        assertPauseAllowed("IN_PROGRESS");
    }

    @Test
    void pauseAllowsPartialCompletedOrder()
    {
        assertPauseAllowed("PARTIAL_COMPLETED");
    }

    @Test
    void pauseWithoutReasonKeepsPayloadNull()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("RELEASED"));

        service.pauseMo(1L, "  ", "tester");

        assertNull(capturedLogPayload());
        assertEquals("PAUSED", updatedOrder().getMoStatus());
    }

    private void assertPauseRejected(String status)
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo(status));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.pauseMo(1L, "换线", "tester"));
        assertTrue(ex.getMessage().contains("不允许暂停"), ex.getMessage());
        verify(moMapper, never()).updateById(any(ProductionOrder.class));
        verifyNoInteractions(stateLogWriter);
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void pauseRejectsDraft()
    {
        assertPauseRejected("DRAFT");
    }

    @Test
    void pauseRejectsCancelled()
    {
        assertPauseRejected("CANCELLED");
    }

    @Test
    void pauseRejectsOverlongReason()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("RELEASED"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.pauseMo(1L, "x".repeat(201), "tester"));
        assertTrue(ex.getMessage().contains("暂停原因不能超过 200"), ex.getMessage());
        verify(moMapper, never()).updateById(any(ProductionOrder.class));
    }

    // ---------- 恢复 ----------

    @Test
    void resumeDerivesPartialCompletedWhenCompletionsExist()
    {
        ProductionOrder paused = mo("PAUSED");
        paused.setCompletedQty(new BigDecimal("3"));
        paused.setActualStartTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(paused);

        service.resumeMo(1L, "tester");

        assertEquals("PARTIAL_COMPLETED", updatedOrder().getMoStatus());
        assertEquals(ProductionOrderStateLogWriter.EVENT_RESUME, capturedLogEvent());
        ProductionOrderStatusEvent event = publishedEvent();
        assertEquals(ProductionOrderStatusEvent.EVENT_RESUME, event.getEventCode());
        assertEquals("PAUSED", event.getFromMoStatus());
        assertEquals("PARTIAL_COMPLETED", event.getToMoStatus());
    }

    @Test
    void resumeDerivesInProgressWhenAlreadyStarted()
    {
        ProductionOrder paused = mo("PAUSED");
        paused.setActualStartTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(paused);

        service.resumeMo(1L, "tester");

        assertEquals("IN_PROGRESS", updatedOrder().getMoStatus());
    }

    @Test
    void resumeDerivesReleasedWhenNotStarted()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("PAUSED"));

        service.resumeMo(1L, "tester");

        assertEquals("RELEASED", updatedOrder().getMoStatus());
    }

    @Test
    void resumeRejectsNonPausedOrder()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("IN_PROGRESS"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.resumeMo(1L, "tester"));
        assertTrue(ex.getMessage().contains("不允许恢复"), ex.getMessage());
        verify(moMapper, never()).updateById(any(ProductionOrder.class));
        verify(eventPublisher, never()).publishEvent(any());
    }

    // ---------- 关闭 ----------

    @Test
    void closeRejectsUnfinishedReports()
    {
        ProductionOrder inProgress = mo("IN_PROGRESS");
        inProgress.setCompletedQty(new BigDecimal("2"));
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(inProgress);
        when(reportMapper.selectList(any())).thenReturn(List.of(report("5")));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.closeMo(1L, "订单取消", "tester"));
        assertTrue(ex.getMessage().contains("存在已报工未完工入库的数量"), ex.getMessage());
        verifyNoInteractions(qualityHoldService, reservationService, stateLogWriter);
        verify(eventPublisher, never()).publishEvent(any());
    }

    private void stubCleanCloseInputs()
    {
        ProductionOrder inProgress = mo("IN_PROGRESS");
        inProgress.setCompletedQty(new BigDecimal("4"));
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(inProgress);
        when(reportMapper.selectList(any())).thenReturn(List.of(report("4")));
        when(suggestionMapper.selectList(any())).thenReturn(List.of());
    }

    @Test
    void closeRejectsHeldQualityHold()
    {
        stubCleanCloseInputs();
        stubHolds(QmsStatus.HoldStatus.HELD);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.closeMo(1L, "订单取消", "tester"));
        assertTrue(ex.getMessage().contains("有效质量冻结"), ex.getMessage());
        verifyNoInteractions(reservationService, stateLogWriter);
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void closeRejectsPartialReleaseHold()
    {
        stubCleanCloseInputs();
        stubHolds(QmsStatus.HoldStatus.PARTIAL_RELEASE);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.closeMo(1L, "订单取消", "tester"));
        assertTrue(ex.getMessage().contains("有效质量冻结"), ex.getMessage());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void closeQueriesHoldsByMaterialOnlyWhenProductNotBatchManaged()
    {
        stubCleanCloseInputs();
        stubHolds(null);
        stubCloseTail();

        service.closeMo(1L, null, "tester");

        ArgumentCaptor<QmQualityHold> query = ArgumentCaptor.forClass(QmQualityHold.class);
        verify(qualityHoldService, times(2)).selectPage(any(), query.capture());
        assertEquals(900L, query.getAllValues().get(0).getMaterialId().longValue());
        assertNull(query.getAllValues().get(0).getBatchNo());
        assertEquals(QmsStatus.HoldStatus.HELD, query.getAllValues().get(0).getHoldStatus());
        assertEquals(QmsStatus.HoldStatus.PARTIAL_RELEASE, query.getAllValues().get(1).getHoldStatus());
    }

    @Test
    void closeQueriesHoldsByMoNoBatchWhenProductBatchManaged()
    {
        inject(service, "materialInfoFiller", materialInfoFiller("1"));
        stubCleanCloseInputs();
        stubHolds(null);
        stubCloseTail();

        service.closeMo(1L, null, "tester");

        ArgumentCaptor<QmQualityHold> query = ArgumentCaptor.forClass(QmQualityHold.class);
        verify(qualityHoldService, times(2)).selectPage(any(), query.capture());
        assertEquals("MO-202612-00001", query.getAllValues().get(0).getBatchNo());
    }

    @Test
    void closeRejectsOpenPurchaseSuggestion()
    {
        stubCleanCloseInputs();
        stubHolds(null);
        MrpPurchaseSuggestion open = new MrpPurchaseSuggestion();
        open.setId(55L);
        open.setMaterialId(901L);
        open.setStatus("OPEN");
        when(suggestionMapper.selectList(any())).thenReturn(List.of(open));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.closeMo(1L, "订单取消", "tester"));
        assertTrue(ex.getMessage().contains("未处理的 MRP 采购建议"), ex.getMessage());
        verifyNoInteractions(reservationService, stateLogWriter);
        verify(eventPublisher, never()).publishEvent(any());
    }

    /** 正常关闭的尾部桩：一条有效预占 + 一行仍带着锁定数量 */
    private void stubCloseTail()
    {
        InventoryReservation reservation = new InventoryReservation();
        reservation.setId(500L);
        reservation.setReservedQty(new BigDecimal("3"));
        reservation.setFulfilledQty(BigDecimal.ZERO);
        when(allocationService.listActiveBySourceDoc(anyString(), eq(1L)))
                .thenReturn(List.of(reservation));
        ProductionOrderMaterial line = new ProductionOrderMaterial();
        line.setId(11L);
        line.setMoId(1L);
        line.setLineNo(10);
        line.setReservedQty(new BigDecimal("2"));
        when(moMaterialMapper.selectList(any())).thenReturn(List.of(line));
    }

    @Test
    void closeReleasesReservationsAndMarksClosed()
    {
        stubCleanCloseInputs();
        stubHolds(null);
        stubCloseTail();

        service.closeMo(1L, "客户取消订单", "tester");

        // 残留预占释放 + 行上锁定数量归零
        verify(reservationService).release(500L, "tester");
        ArgumentCaptor<ProductionOrderMaterial> lineUpdate =
                ArgumentCaptor.forClass(ProductionOrderMaterial.class);
        verify(moMaterialMapper).updateById(lineUpdate.capture());
        assertEquals(0, lineUpdate.getValue().getReservedQty().signum());

        ProductionOrder update = updatedOrder();
        assertEquals("CLOSED", update.getMoStatus());
        assertEquals("RELEASED", update.getMaterialReserveStatus());
        assertNotNull(update.getActualEndTime());

        assertEquals(ProductionOrderStateLogWriter.EVENT_CLOSE, capturedLogEvent());
        assertTrue(capturedLogPayload().contains("\"reason\":\"客户取消订单\""), capturedLogPayload());
        ProductionOrderStatusEvent event = publishedEvent();
        assertEquals(ProductionOrderStatusEvent.EVENT_CLOSE, event.getEventCode());
        assertEquals("IN_PROGRESS", event.getFromMoStatus());
        assertEquals("CLOSED", event.getToMoStatus());
    }

    @Test
    void closeKeepsExistingActualEndTimeWhenCompletedOrderClosed()
    {
        ProductionOrder completed = mo("COMPLETED");
        completed.setCompletedQty(new BigDecimal("10"));
        completed.setActualEndTime(LocalDateTime.of(2026, 12, 10, 17, 0));
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(completed);
        when(reportMapper.selectList(any())).thenReturn(List.of(report("10")));
        stubHolds(null);
        when(suggestionMapper.selectList(any())).thenReturn(List.of());
        when(allocationService.listActiveBySourceDoc(anyString(), eq(1L))).thenReturn(List.of());
        when(moMaterialMapper.selectList(any())).thenReturn(List.of());

        service.closeMo(1L, null, "tester");

        ProductionOrder update = updatedOrder();
        assertEquals("CLOSED", update.getMoStatus());
        // 已完工工单的 actualEndTime 保持原值（不回填、不覆盖），updateById 忽略 null
        assertNull(update.getActualEndTime());
        assertNull(capturedLogPayload());
    }

    private void assertCloseRejected(String status)
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo(status));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.closeMo(1L, "取消", "tester"));
        assertTrue(ex.getMessage().contains("不允许关闭"), ex.getMessage());
        verify(moMapper, never()).updateById(any(ProductionOrder.class));
        verifyNoInteractions(qualityHoldService, reservationService, stateLogWriter);
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void closeRejectsDraft()
    {
        assertCloseRejected("DRAFT");
    }

    @Test
    void closeRejectsCancelled()
    {
        assertCloseRejected("CANCELLED");
    }

    @Test
    void closeRejectsAlreadyClosed()
    {
        assertCloseRejected("CLOSED");
    }
}
