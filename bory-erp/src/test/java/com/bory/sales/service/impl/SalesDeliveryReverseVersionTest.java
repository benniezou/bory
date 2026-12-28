package com.bory.sales.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DateUtils;
import com.bory.gad.site.mapper.SiteMapper;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryIssueService;
import com.bory.material.service.MaterialInfoFiller;
import com.bory.sales.domain.SalesDelivery;
import com.bory.sales.domain.SalesDeliveryLine;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.domain.SalesOrderLine;
import com.bory.sales.mapper.SalesDeliveryLineMapper;
import com.bory.sales.mapper.SalesDeliveryMapper;
import com.bory.sales.mapper.SalesOrderLineMapper;
import com.bory.sales.mapper.SalesOrderMapper;
import com.bory.system.service.IBusinessCodeService;

/**
 * 发货红冲：状态机顺序、乐观锁版本校验、原因透传与后续库存/订单回滚链路。
 */
@ExtendWith(MockitoExtension.class)
class SalesDeliveryReverseVersionTest
{
    private static final Long DELIVERY_ID = 100L;

    private static final Long ORDER_ID = 200L;

    private static final Long ORDER_LINE_ID = 300L;

    private static final Long STOCK_DOC_ID = 500L;

    private static final String OPERATOR = "admin";

    @Mock
    private SalesDeliveryMapper deliveryMapper;

    @Mock
    private SalesDeliveryLineMapper deliveryLineMapper;

    @Mock
    private SalesOrderMapper orderMapper;

    @Mock
    private SalesOrderLineMapper orderLineMapper;

    @Mock
    private InventoryReservationMapper reservationMapper;

    @Mock
    private IInventoryIssueService issueService;

    @Mock
    private MaterialInfoFiller materialInfoFiller;

    @Mock
    private SiteMapper siteMapper;

    @Mock
    private IBusinessCodeService businessCodeService;

    @InjectMocks
    private SalesDeliveryServiceImpl service;

    @Test
    void alreadyReversedReturnsZeroBeforeVersionCheck()
    {
        SalesDelivery delivery = delivery("REVERSED", new Date(1_796_000_000_000L), STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);

        int written = service.reverseDelivery(DELIVERY_ID, "2000-01-01 00:00:00", "重复红冲", OPERATOR);

        assertEquals(0, written);
        verify(deliveryMapper, never()).markReversedIfPosted(any(), any(), any());
        verify(deliveryMapper, never()).updateById(any(SalesDelivery.class));
        verifyNoInteractions(orderMapper, orderLineMapper, issueService, deliveryLineMapper);
    }

    @Test
    void nonPostedDeliveryIsRejected()
    {
        SalesDelivery delivery = delivery("DRAFT", new Date(1_796_000_000_000L), STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reverseDelivery(DELIVERY_ID, "2026-12-27 10:00:00", "原因", OPERATOR));

        assertEquals("仅已出库的发货单允许红冲", ex.getMessage());
        verify(deliveryMapper, never()).markReversedIfPosted(any(), any(), any());
        verify(deliveryMapper, never()).updateById(any(SalesDelivery.class));
        verifyNoInteractions(orderMapper, orderLineMapper, issueService, deliveryLineMapper);
    }

    @Test
    void mismatchedVersionRejectedAsConflictWithoutSideEffects()
    {
        SalesDelivery delivery = delivery("POSTED", new Date(1_796_000_000_000L), STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reverseDelivery(DELIVERY_ID, "2000-01-01 00:00:00", "原因", OPERATOR));

        assertEquals("发货单已被他人修改或处理，请刷新后重试", ex.getMessage());
        assertEquals(Integer.valueOf(HttpStatus.CONFLICT), ex.getCode());
        verify(deliveryMapper, never()).markReversedIfPosted(any(), any(), any());
        verify(deliveryMapper, never()).updateById(any(SalesDelivery.class));
        verify(orderMapper, never()).selectByIdForUpdate(any());
        verifyNoInteractions(orderLineMapper, issueService, deliveryLineMapper);
    }

    @Test
    void matchedVersionRunsFullReverseAndRollsBackOrderProgress()
    {
        Date modified = new Date(1_796_000_000_000L);
        String version = DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, modified);
        SalesDelivery delivery = delivery("POSTED", modified, STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);
        when(deliveryMapper.markReversedIfPosted(DELIVERY_ID, version, OPERATOR)).thenReturn(1);
        SalesOrder order = new SalesOrder();
        order.setId(ORDER_ID);
        order.setOrderNo("SO-001");
        order.setOrderStatus("PARTIAL_DELIVERED");
        when(orderMapper.selectByIdForUpdate(ORDER_ID)).thenReturn(order);
        when(issueService.reverseIssue(STOCK_DOC_ID, OPERATOR)).thenReturn(4);

        SalesDeliveryLine line = new SalesDeliveryLine();
        line.setOrderLineId(ORDER_LINE_ID);
        line.setShipQty(new BigDecimal("2.000000"));
        when(deliveryLineMapper.selectList(any())).thenReturn(List.of(line));

        SalesOrderLine beforeReverse = new SalesOrderLine();
        beforeReverse.setId(ORDER_LINE_ID);
        beforeReverse.setOrderQty(new BigDecimal("5.000000"));
        beforeReverse.setDeliveredQty(new BigDecimal("2.000000"));
        beforeReverse.setLineStatus("PARTIAL");
        when(orderLineMapper.selectById(ORDER_LINE_ID)).thenReturn(beforeReverse);

        SalesOrderLine afterReverse = new SalesOrderLine();
        afterReverse.setId(ORDER_LINE_ID);
        afterReverse.setOrderQty(new BigDecimal("5.000000"));
        afterReverse.setDeliveredQty(new BigDecimal("0.000000"));
        afterReverse.setLineStatus("OPEN");
        when(orderLineMapper.selectList(any())).thenReturn(List.of(afterReverse));

        int written = service.reverseDelivery(DELIVERY_ID, "  " + version + "  ", "客户取消订单", OPERATOR);

        assertEquals(4, written);
        verify(deliveryMapper).markReversedIfPosted(DELIVERY_ID, version, OPERATOR);
        InOrder reversalOrder = inOrder(deliveryMapper, issueService);
        reversalOrder.verify(deliveryMapper).markReversedIfPosted(DELIVERY_ID, version, OPERATOR);
        reversalOrder.verify(issueService).reverseIssue(STOCK_DOC_ID, OPERATOR);
        verify(deliveryMapper, never()).updateById(any(SalesDelivery.class));

        ArgumentCaptor<SalesOrderLine> lineCaptor = ArgumentCaptor.forClass(SalesOrderLine.class);
        verify(orderLineMapper).updateById(lineCaptor.capture());
        assertEquals(ORDER_LINE_ID, lineCaptor.getValue().getId());
        assertEquals(0, lineCaptor.getValue().getDeliveredQty().compareTo(BigDecimal.ZERO));
        assertEquals("OPEN", lineCaptor.getValue().getLineStatus());
        assertEquals(OPERATOR, lineCaptor.getValue().getUpdateBy());

        ArgumentCaptor<SalesOrder> orderCaptor = ArgumentCaptor.forClass(SalesOrder.class);
        verify(orderMapper).updateById(orderCaptor.capture());
        assertEquals(ORDER_ID, orderCaptor.getValue().getId());
        assertEquals("APPROVED", orderCaptor.getValue().getOrderStatus());
        assertEquals(OPERATOR, orderCaptor.getValue().getUpdateBy());
    }

    @Test
    void twoArgOverloadSkipsVersionCheck()
    {
        SalesDelivery delivery = delivery("POSTED", new Date(1_796_000_000_000L), STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);
        when(deliveryMapper.markReversedIfPosted(eq(DELIVERY_ID), isNull(), eq(OPERATOR))).thenReturn(1);
        SalesOrder order = new SalesOrder();
        order.setId(ORDER_ID);
        when(orderMapper.selectByIdForUpdate(ORDER_ID)).thenReturn(order);
        when(issueService.reverseIssue(STOCK_DOC_ID, OPERATOR)).thenReturn(1);
        when(deliveryLineMapper.selectList(any())).thenReturn(List.of());

        SalesOrderLine afterReverse = new SalesOrderLine();
        afterReverse.setOrderQty(new BigDecimal("5.000000"));
        afterReverse.setDeliveredQty(BigDecimal.ZERO);
        afterReverse.setLineStatus("OPEN");
        when(orderLineMapper.selectList(any())).thenReturn(List.of(afterReverse));

        int written = service.reverseDelivery(DELIVERY_ID, OPERATOR);

        assertEquals(1, written);
        ArgumentCaptor<SalesOrder> orderCaptor = ArgumentCaptor.forClass(SalesOrder.class);
        verify(orderMapper).updateById(orderCaptor.capture());
        assertEquals("APPROVED", orderCaptor.getValue().getOrderStatus());
        verify(deliveryMapper).markReversedIfPosted(eq(DELIVERY_ID), isNull(), eq(OPERATOR));
        verify(deliveryMapper, never()).updateById(any(SalesDelivery.class));
    }

    @Test
    void blankVersionInFourArgOverloadSkipsCheck()
    {
        SalesDelivery delivery = delivery("POSTED", new Date(1_796_000_000_000L), STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);
        when(deliveryMapper.markReversedIfPosted(eq(DELIVERY_ID), isNull(), eq(OPERATOR))).thenReturn(1);
        SalesOrder order = new SalesOrder();
        order.setId(ORDER_ID);
        when(orderMapper.selectByIdForUpdate(ORDER_ID)).thenReturn(order);
        when(issueService.reverseIssue(STOCK_DOC_ID, OPERATOR)).thenReturn(2);
        when(deliveryLineMapper.selectList(any())).thenReturn(List.of());
        when(orderLineMapper.selectList(any())).thenReturn(List.of());

        int written = service.reverseDelivery(DELIVERY_ID, "   ", null, OPERATOR);

        assertEquals(2, written);
        verify(deliveryMapper).markReversedIfPosted(eq(DELIVERY_ID), isNull(), eq(OPERATOR));
        verify(issueService).reverseIssue(STOCK_DOC_ID, OPERATOR);
    }

    @Test
    void conditionalUpdateZeroRowsRejectedAsConflictWithoutSideEffects()
    {
        Date modified = new Date(1_796_000_000_000L);
        String version = DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, modified);
        SalesDelivery delivery = delivery("POSTED", modified, STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);
        when(deliveryMapper.markReversedIfPosted(DELIVERY_ID, version, OPERATOR)).thenReturn(0);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reverseDelivery(DELIVERY_ID, version, "并发红冲", OPERATOR));

        assertEquals("发货单已被他人修改或处理，请刷新后重试", ex.getMessage());
        assertEquals(Integer.valueOf(HttpStatus.CONFLICT), ex.getCode());
        verify(deliveryMapper).markReversedIfPosted(DELIVERY_ID, version, OPERATOR);
        verify(deliveryMapper, never()).updateById(any(SalesDelivery.class));
        verifyNoInteractions(orderMapper, orderLineMapper, issueService, deliveryLineMapper);
    }

    @Test
    void ledgerFailurePropagatesForTransactionRollback()
    {
        Date modified = new Date(1_796_000_000_000L);
        String version = DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, modified);
        SalesDelivery delivery = delivery("POSTED", modified, STOCK_DOC_ID);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);
        when(deliveryMapper.markReversedIfPosted(DELIVERY_ID, version, OPERATOR)).thenReturn(1);
        SalesOrder order = new SalesOrder();
        order.setId(ORDER_ID);
        when(orderMapper.selectByIdForUpdate(ORDER_ID)).thenReturn(order);
        when(issueService.reverseIssue(STOCK_DOC_ID, OPERATOR))
                .thenThrow(new IllegalStateException("库存台账扣减失败"));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.reverseDelivery(DELIVERY_ID, version, "台账异常测试", OPERATOR));

        assertEquals("库存台账扣减失败", ex.getMessage());
        verify(deliveryMapper).markReversedIfPosted(DELIVERY_ID, version, OPERATOR);
        verify(issueService).reverseIssue(STOCK_DOC_ID, OPERATOR);
        verify(orderMapper, never()).updateById(any(SalesOrder.class));
        verifyNoInteractions(orderLineMapper, deliveryLineMapper);
    }

    @Test
    void missingStockDocRejectedAfterVersionCheck()
    {
        Date modified = new Date(1_796_000_000_000L);
        String version = DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, modified);
        SalesDelivery delivery = delivery("POSTED", modified, null);
        when(deliveryMapper.selectByIdForUpdate(DELIVERY_ID)).thenReturn(delivery);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.reverseDelivery(DELIVERY_ID, version, "原因", OPERATOR));

        assertEquals("发货单缺少库存出库单关联，无法红冲", ex.getMessage());
        verify(deliveryMapper, never()).markReversedIfPosted(any(), any(), any());
        verifyNoInteractions(orderMapper, issueService, deliveryLineMapper);
    }

    private static SalesDelivery delivery(String status, Date modified, Long stockDocId)
    {
        SalesDelivery delivery = new SalesDelivery();
        delivery.setId(DELIVERY_ID);
        delivery.setDeliveryNo("SD-001");
        delivery.setOrderId(ORDER_ID);
        delivery.setDeliveryStatus(status);
        delivery.setStockDocId(stockDocId);
        delivery.setGmtModified(modified);
        return delivery;
    }
}
