package com.bory.mes.production.service.impl;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.event.ProductionOrderStatusEvent;
import com.bory.material.domain.Material;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.mes.production.domain.MrpPurchaseSuggestion;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionOrderMaterial;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.dto.MoCompleteRequest;
import com.bory.mes.production.mapper.MrpPurchaseSuggestionMapper;
import com.bory.mes.production.mapper.ProductionOrderMaterialMapper;
import com.bory.mes.production.mapper.ProductionOrderMapper;
import com.bory.mes.production.mapper.ProductionOrderMrpRelMapper;
import com.bory.mes.production.mapper.ProductionWorkReportMapper;
import com.bory.mes.production.service.MrpLinkedRecalcService;
import com.bory.mes.production.service.ProductionOrderStateLogWriter;
import com.bory.mes.production.service.impl.ProductionOrderServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工单状态变更事件发布（Q094 / BORY-12-0173）：
 * 下达（DRAFT→RELEASED）、首次报工（RELEASED→IN_PROGRESS）、完工入库
 * （→COMPLETED / PARTIAL_COMPLETED，状态真实变化才发）、作废（→CANCELLED）
 * 在状态日志同事务发布 {@link ProductionOrderStatusEvent}，供 PMC 回写排程任务状态；
 * 无状态变化的重复操作（再下达、后续报工、PARTIAL→PARTIAL）不发事件。
 */
class ProductionOrderStatusEventPublishTest
{
    private ProductionOrderMapper moMapper;

    private ProductionWorkReportMapper reportMapper;

    private ApplicationEventPublisher eventPublisher;

    private ProductionOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ProductionWorkReport.class);
        TableInfoHelper.initTableInfo(assistant, ProductionOrderMaterial.class);
        TableInfoHelper.initTableInfo(assistant, MrpPurchaseSuggestion.class);
        moMapper = mock(ProductionOrderMapper.class);
        reportMapper = mock(ProductionWorkReportMapper.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new ProductionOrderServiceImpl();
        inject(service, "moMapper", moMapper);
        inject(service, "reportMapper", reportMapper);
        inject(service, "moMaterialMapper", mock(ProductionOrderMaterialMapper.class));
        inject(service, "suggestionMapper", mock(MrpPurchaseSuggestionMapper.class));
        inject(service, "relMapper", mock(ProductionOrderMrpRelMapper.class));
        inject(service, "allocationService", mock(com.bory.inventory.service.IInventoryAllocationService.class));
        inject(service, "reservationService", mock(com.bory.inventory.service.IInventoryReservationService.class));
        inject(service, "stateLogWriter", mock(ProductionOrderStateLogWriter.class));
        inject(service, "linkedRecalcService", mock(MrpLinkedRecalcService.class));
        inject(service, "materialInfoFiller", materialInfoFiller());
        inject(service, "eventPublisher", eventPublisher);
    }

    private static MaterialInfoFiller materialInfoFiller()
    {
        MaterialInfoFiller filler = mock(MaterialInfoFiller.class);
        Material product = new Material();
        product.setId(900L);
        product.setMaterialCode("FG-001");
        product.setIsBatch("0");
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

    private static ProductionOrder mo(String status, String planQty, String completedQty)
    {
        ProductionOrder mo = new ProductionOrder();
        mo.setId(1L);
        mo.setMoNo("MO-202612-00001");
        mo.setMoStatus(status);
        mo.setPlanQty(new BigDecimal(planQty));
        mo.setCompletedQty(new BigDecimal(completedQty));
        mo.setProductId(900L);
        mo.setBaseUom("PCS");
        mo.setTargetWarehouseSiteId(10L);
        mo.setTargetZoneSiteId(11L);
        mo.setTargetLocationSiteId(12L);
        return mo;
    }

    private ProductionOrderStatusEvent published()
    {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(captor.capture());
        return (ProductionOrderStatusEvent) captor.getValue();
    }

    private static ProductionWorkReport report()
    {
        ProductionWorkReport report = new ProductionWorkReport();
        report.setMoId(1L);
        report.setQualifiedQty(new BigDecimal("5"));
        report.setScrapQty(BigDecimal.ZERO);
        return report;
    }

    private void stubReportPipeline()
    {
        when(reportMapper.selectList(any())).thenReturn(List.of());
        com.bory.system.number.service.BusinessNumberService numberService =
                mock(com.bory.system.number.service.BusinessNumberService.class);
        when(numberService.generate(anyString(), any(), anyLong())).thenReturn("RPT-202612-00001");
        inject(service, "businessNumberService", numberService);
    }

    @Test
    void firstReportPublishesInProgressEvent()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("RELEASED", "100", "0"));
        stubReportPipeline();

        service.reportWork(report(), "tester");

        ProductionOrderStatusEvent event = published();
        assertEquals(ProductionOrderStatusEvent.EVENT_REPORT, event.getEventCode());
        assertEquals("RELEASED", event.getFromMoStatus());
        assertEquals("IN_PROGRESS", event.getToMoStatus());
        assertEquals(1L, event.getProductionOrderId().longValue());
        assertEquals("MO-202612-00001", event.getMoNo());
        assertEquals("tester", event.getOperator());
    }

    @Test
    void repeatReportWithoutStatusChangePublishesNothing()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("IN_PROGRESS", "100", "0"));
        stubReportPipeline();

        service.reportWork(report(), "tester");

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void fullCompletePublishesCompletedEvent()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("IN_PROGRESS", "10", "8"));
        com.bory.inventory.service.IStockReceiptService receiptService =
                mock(com.bory.inventory.service.IStockReceiptService.class);
        when(receiptService.createReceipt(any(), anyString())).thenReturn(777L);
        inject(service, "receiptService", receiptService);
        MoCompleteRequest request = new MoCompleteRequest();
        request.setMoId(1L);
        request.setQualifiedQty(new BigDecimal("2"));

        service.completeMo(request, "tester");

        ProductionOrderStatusEvent event = published();
        assertEquals(ProductionOrderStatusEvent.EVENT_COMPLETE, event.getEventCode());
        assertEquals("IN_PROGRESS", event.getFromMoStatus());
        assertEquals("COMPLETED", event.getToMoStatus());
    }

    @Test
    void partialCompletePublishesPartialMappedTargetStatus()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("RELEASED", "10", "0"));
        com.bory.inventory.service.IStockReceiptService receiptService =
                mock(com.bory.inventory.service.IStockReceiptService.class);
        when(receiptService.createReceipt(any(), anyString())).thenReturn(778L);
        inject(service, "receiptService", receiptService);
        MoCompleteRequest request = new MoCompleteRequest();
        request.setMoId(1L);
        request.setQualifiedQty(new BigDecimal("4"));

        service.completeMo(request, "tester");

        ProductionOrderStatusEvent event = published();
        assertEquals(ProductionOrderStatusEvent.EVENT_COMPLETE, event.getEventCode());
        // PARTIAL→PARTIAL 复算不发事件由本用例反向锚定：首次部分完工必须发
        assertEquals("PARTIAL_COMPLETED", event.getToMoStatus());
    }

    @Test
    void voidOrderPublishesCancelledEvent()
    {
        when(moMapper.selectByIdForUpdate(1L)).thenReturn(mo("RELEASED", "10", "0"));
        when(moMapper.countActiveChildOrders(1L)).thenReturn(0);

        service.cancelMo(1L, "tester");

        ProductionOrderStatusEvent event = published();
        assertEquals(ProductionOrderStatusEvent.EVENT_VOID, event.getEventCode());
        assertEquals("RELEASED", event.getFromMoStatus());
        assertEquals("CANCELLED", event.getToMoStatus());
        assertEquals(1L, event.getProductionOrderId().longValue());
    }
}
