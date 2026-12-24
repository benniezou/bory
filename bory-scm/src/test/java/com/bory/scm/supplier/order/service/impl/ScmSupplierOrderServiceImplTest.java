package com.bory.scm.supplier.order.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.mapper.ScmSupplierMapper;
import com.bory.scm.supplier.master.support.ScmNumberService;
import com.bory.scm.supplier.order.domain.ScmSupplierOrder;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmation;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderConfirmationLine;
import com.bory.scm.supplier.order.domain.ScmSupplierOrderLine;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationCreateRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationLineRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.ConfirmationReviewRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderLineSyncRequest;
import com.bory.scm.supplier.order.dto.ScmSupplierOrderDtos.OrderSyncRequest;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderConfirmationLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderConfirmationMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderLineMapper;
import com.bory.scm.supplier.order.mapper.ScmSupplierOrderMapper;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.ConfirmationVO;
import com.bory.scm.supplier.order.vo.ScmSupplierOrderVOs.OrderDetailVO;

class ScmSupplierOrderServiceImplTest
{
    private ScmSupplierOrderMapper orderMapper;
    private ScmSupplierOrderLineMapper lineMapper;
    private ScmSupplierOrderConfirmationMapper confirmationMapper;
    private ScmSupplierOrderConfirmationLineMapper confirmationLineMapper;
    private ScmSupplierMapper supplierMapper;
    private ScmNumberService numberService;
    private ScmSupplierOrderServiceImpl service;

    @BeforeEach
    void setUp()
    {
        initTableInfo(ScmSupplierOrder.class);
        initTableInfo(ScmSupplierOrderLine.class);
        initTableInfo(ScmSupplierOrderConfirmation.class);
        initTableInfo(ScmSupplierOrderConfirmationLine.class);
        orderMapper = mock(ScmSupplierOrderMapper.class);
        lineMapper = mock(ScmSupplierOrderLineMapper.class);
        confirmationMapper = mock(ScmSupplierOrderConfirmationMapper.class);
        confirmationLineMapper = mock(ScmSupplierOrderConfirmationLineMapper.class);
        supplierMapper = mock(ScmSupplierMapper.class);
        numberService = mock(ScmNumberService.class);
        when(orderMapper.insert(any(ScmSupplierOrder.class))).thenReturn(1);
        when(orderMapper.updateById(any(ScmSupplierOrder.class))).thenReturn(1);
        when(lineMapper.insert(any(ScmSupplierOrderLine.class))).thenReturn(1);
        when(lineMapper.updateById(any(ScmSupplierOrderLine.class))).thenReturn(1);
        when(confirmationMapper.insert(any(ScmSupplierOrderConfirmation.class))).thenReturn(1);
        when(confirmationMapper.updateById(any(ScmSupplierOrderConfirmation.class))).thenReturn(1);
        when(confirmationLineMapper.insert(any(ScmSupplierOrderConfirmationLine.class))).thenReturn(1);
        when(numberService.next(eq("SCM_SUPPLIER_ORDER"), anyLong()))
                .thenReturn("SCM-SO-202612-000001");
        when(numberService.next(eq("SCM_SUPPLIER_ORDER_CONFIRMATION"), anyLong()))
                .thenReturn("SCM-SOC-202612-000001");
        ScmSupplier supplier = new ScmSupplier();
        supplier.setId(10L);
        supplier.setSupplierCode("S0001");
        supplier.setSupplierName("宁波精密制造有限公司");
        supplier.setDeleted(0);
        when(supplierMapper.selectById(10L)).thenReturn(supplier);
        service = new ScmSupplierOrderServiceImpl(orderMapper, lineMapper, confirmationMapper,
                confirmationLineMapper, supplierMapper, numberService);
    }

    private static void initTableInfo(Class<?> type)
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, type);
    }

    private static OrderSyncRequest syncRequest(String version, String lineId, String lineNo,
            BigDecimal quantity)
    {
        return new OrderSyncRequest("PUR", "PUR-ORDER-9001", "PO-2026-0001", version, 10L,
                "STANDARD", "CNY", new BigDecimal("1000.00"), LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 30), "APPROVED",
                List.of(new OrderLineSyncRequest(lineId, lineNo, 200L, "M-001", "轴承", "Φ20",
                        "PCS", quantity, LocalDate.of(2026, 12, 30), 300L, 400L, 500L, 600L,
                        700L, "APPROVED")));
    }

    private static ScmSupplierOrder order(Long id, String version)
    {
        ScmSupplierOrder order = new ScmSupplierOrder();
        order.setId(id);
        order.setScmOrderCode("SCM-SO-202612-000001");
        order.setSourceSystem("PUR");
        order.setSourceOrderId("PUR-ORDER-9001");
        order.setSourceOrderCode("PO-2026-0001");
        order.setSourceVersion(version);
        order.setSupplierId(10L);
        order.setSupplierCodeSnapshot("S0001");
        order.setSupplierNameSnapshot("宁波精密制造有限公司");
        order.setOrderType("STANDARD");
        order.setCurrencyCode("CNY");
        order.setOrderAmountSnapshot(new BigDecimal("1000.00"));
        order.setOrderDate(LocalDate.of(2026, 12, 20));
        order.setRequestedDeliveryDate(LocalDate.of(2026, 12, 30));
        order.setOrderStatusSnapshot("APPROVED");
        order.setCollaborationStatus("PENDING_CONFIRMATION");
        order.setCreatedAt(LocalDateTime.now());
        return order;
    }

    private static ScmSupplierOrderLine line(Long id, Long orderId, BigDecimal orderQty,
            BigDecimal confirmedQty)
    {
        ScmSupplierOrderLine line = new ScmSupplierOrderLine();
        line.setId(id);
        line.setSupplierOrderId(orderId);
        line.setSourceOrderLineId("PUR-LINE-1");
        line.setSourceOrderLineNo("10");
        line.setMaterialId(200L);
        line.setMaterialCodeSnapshot("M-001");
        line.setMaterialNameSnapshot("轴承");
        line.setUnitCode("PCS");
        line.setOrderQuantity(orderQty);
        line.setConfirmedQuantity(confirmedQty);
        line.setDeliveredQuantity(BigDecimal.ZERO);
        line.setReceivedQuantitySnapshot(BigDecimal.ZERO);
        line.setRequestedDeliveryDate(LocalDate.of(2026, 12, 30));
        line.setReceiveLocationId(700L);
        line.setLineStatusSnapshot("APPROVED");
        line.setSourceVersion("1");
        return line;
    }

    @Test
    void syncOrderCreatesOrderAndLinesWithGeneratedCodeAndSnapshots()
    {
        when(orderMapper.selectBySourceForUpdate("PUR", "PUR-ORDER-9001")).thenReturn(null);

        OrderDetailVO result = service.syncOrder(syncRequest("1", "PUR-LINE-1", "10",
                new BigDecimal("100")), 9L);

        assertNotNull(result.order().id());
        assertEquals("SCM-SO-202612-000001", result.order().scmOrderCode());
        assertEquals("PENDING_CONFIRMATION", result.order().collaborationStatus());
        assertEquals("S0001", result.order().supplierCodeSnapshot());
        assertEquals("宁波精密制造有限公司", result.order().supplierNameSnapshot());
        assertNotNull(result.order().lastSyncedAt());
        ArgumentCaptor<ScmSupplierOrderLine> lineCap = ArgumentCaptor.forClass(
                ScmSupplierOrderLine.class);
        verify(lineMapper).insert(lineCap.capture());
        ScmSupplierOrderLine insertedLine = lineCap.getValue();
        assertEquals("PUR-LINE-1", insertedLine.getSourceOrderLineId());
        assertEquals(0, insertedLine.getConfirmedQuantity().compareTo(BigDecimal.ZERO));
        assertEquals(0, insertedLine.getDeliveredQuantity().compareTo(BigDecimal.ZERO));
        assertEquals(700L, insertedLine.getReceiveLocationId());
        verify(orderMapper).insert(any(ScmSupplierOrder.class));
    }

    @Test
    void syncOrderRejectsStaleVersionAndUpdatesNewerVersionWithoutLosingCumulativeQuantities()
    {
        ScmSupplierOrder existing = order(50L, "2");
        when(orderMapper.selectBySourceForUpdate("PUR", "PUR-ORDER-9001")).thenReturn(existing);
        ServiceException stale = assertThrows(ServiceException.class,
                () -> service.syncOrder(syncRequest("1", "PUR-LINE-1", "10",
                        new BigDecimal("100")), 9L));
        assertEquals("来源订单版本不是最新版本，拒绝旧版本覆盖", stale.getMessage());
        verify(orderMapper, never()).updateById(any(ScmSupplierOrder.class));

        ScmSupplierOrderLine existingLine = line(60L, 50L, new BigDecimal("100"),
                new BigDecimal("80"));
        when(lineMapper.selectByOrderId(50L)).thenReturn(List.of(existingLine));
        when(orderMapper.selectBySourceForUpdate("PUR", "PUR-ORDER-9001")).thenReturn(existing);

        OrderDetailVO updated = service.syncOrder(syncRequest("3", "PUR-LINE-1", "10",
                new BigDecimal("120")), 9L);
        assertEquals("SCM-SO-202612-000001", updated.order().scmOrderCode());
        assertEquals("3", existing.getSourceVersion());
        ArgumentCaptor<ScmSupplierOrderLine> lineCap = ArgumentCaptor.forClass(
                ScmSupplierOrderLine.class);
        verify(lineMapper).updateById(lineCap.capture());
        ScmSupplierOrderLine updatedLine = lineCap.getValue();
        assertEquals(0, updatedLine.getConfirmedQuantity().compareTo(new BigDecimal("80")));
        assertEquals(0, updatedLine.getOrderQuantity().compareTo(new BigDecimal("120")));
        verify(lineMapper, never()).insert(any(ScmSupplierOrderLine.class));
    }

    @Test
    void createConfirmationComputesRoundPreventsDuplicateRequestAndDoesNotChangeOrderLine()
    {
        ScmSupplierOrder existing = order(50L, "1");
        when(orderMapper.selectById(50L)).thenReturn(existing);
        when(lineMapper.selectByOrderId(50L)).thenReturn(List.of(
                line(60L, 50L, new BigDecimal("100"), BigDecimal.ZERO)));
        when(confirmationMapper.selectBySourceRequest("PORTAL", "REQ-1")).thenReturn(null);
        when(confirmationMapper.selectMaxRound(50L)).thenReturn(2);
        ConfirmationCreateRequest request = new ConfirmationCreateRequest("FULL", "PORTAL", "REQ-1",
                "可按期交付", "SUPPLIER", "U-100", LocalDateTime.of(2026, 12, 21, 10, 0),
                List.of(new ConfirmationLineRequest(60L, new BigDecimal("100"),
                        LocalDate.of(2026, 12, 29), "PUR-LINE-1", "CONFIRMED")));

        ConfirmationVO result = service.createConfirmation(50L, request);

        assertEquals("SCM-SOC-202612-000001", result.confirmationCode());
        assertEquals(3, result.confirmationRound());
        assertEquals("SUBMITTED", result.confirmationStatus());
        verify(lineMapper, never()).updateById(any(ScmSupplierOrderLine.class));
        verify(confirmationLineMapper).insert(any(ScmSupplierOrderConfirmationLine.class));

        when(confirmationMapper.selectBySourceRequest("PORTAL", "REQ-1"))
                .thenReturn(new ScmSupplierOrderConfirmation());
        assertThrows(ServiceException.class, () -> service.createConfirmation(50L, request));
    }

    @Test
    void acceptConfirmationUpdatesCumulativeQuantityAndPreventsDoubleAcceptAndOverConfirm()
    {
        ScmSupplierOrder existingOrder = order(50L, "1");
        ScmSupplierOrderLine existingLine = line(60L, 50L, new BigDecimal("100"),
                new BigDecimal("30"));
        ScmSupplierOrderConfirmation confirmation = new ScmSupplierOrderConfirmation();
        confirmation.setId(70L);
        confirmation.setSupplierOrderId(50L);
        confirmation.setSupplierId(10L);
        confirmation.setConfirmationRound(1);
        confirmation.setConfirmationType("PARTIAL");
        confirmation.setConfirmationStatus("SUBMITTED");
        ScmSupplierOrderConfirmationLine confirmationLine = new ScmSupplierOrderConfirmationLine();
        confirmationLine.setId(80L);
        confirmationLine.setConfirmationId(70L);
        confirmationLine.setOrderLineId(60L);
        confirmationLine.setConfirmedQuantity(new BigDecimal("60"));
        confirmationLine.setConfirmedDeliveryDate(LocalDate.of(2026, 12, 28));
        confirmationLine.setLineConfirmationStatus("CONFIRMED");
        when(confirmationMapper.selectByIdForUpdate(70L)).thenReturn(confirmation);
        when(orderMapper.selectByIdForUpdate(50L)).thenReturn(existingOrder);
        when(lineMapper.selectByIdForUpdate(60L)).thenReturn(existingLine);
        when(confirmationLineMapper.selectByConfirmationId(70L)).thenReturn(List.of(confirmationLine));

        ConfirmationVO result = service.reviewConfirmation(70L,
                new ConfirmationReviewRequest("ACCEPTED", "确认接受"), 9L);

        assertEquals("ACCEPTED", result.confirmationStatus());
        assertEquals(9L, result.reviewedBy());
        assertEquals(0, existingLine.getConfirmedQuantity().compareTo(new BigDecimal("90")));
        assertEquals(LocalDate.of(2026, 12, 28), existingLine.getConfirmedDeliveryDate());
        assertEquals("PARTIAL_CONFIRMED", existingOrder.getCollaborationStatus());
        verify(lineMapper).updateById(existingLine);

        assertThrows(ServiceException.class, () -> service.reviewConfirmation(70L,
                new ConfirmationReviewRequest("ACCEPTED", "再次确认"), 9L));

        confirmation.setConfirmationStatus("SUBMITTED");
        confirmation.setReviewedBy(null);
        confirmation.setReviewedAt(null);
        ScmSupplierOrderLine almostFull = line(60L, 50L, new BigDecimal("100"),
                new BigDecimal("80"));
        when(confirmationMapper.selectByIdForUpdate(70L)).thenReturn(confirmation);
        when(lineMapper.selectByIdForUpdate(60L)).thenReturn(almostFull);
        ServiceException over = assertThrows(ServiceException.class,
                () -> service.reviewConfirmation(70L,
                        new ConfirmationReviewRequest("ACCEPTED", "超额"), 9L));
        assertEquals("累计确认数量不能超过订单数量", over.getMessage());
    }
}
