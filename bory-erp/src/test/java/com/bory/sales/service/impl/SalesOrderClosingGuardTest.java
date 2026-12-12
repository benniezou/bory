package com.bory.sales.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.mapper.InventoryReservationMapper;
import com.bory.inventory.service.IInventoryIssueService;
import com.bory.sales.domain.SalesDelivery;
import com.bory.sales.domain.SalesOrder;
import com.bory.sales.mapper.SalesDeliveryMapper;
import com.bory.sales.mapper.SalesOrderLineMapper;
import com.bory.sales.mapper.SalesOrderMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 订单作废与发货解耦（SM-5.6-001）：作废订单不得再发草稿发货单，
 * 作废时同步取消草稿发货单，避免留下可继续过账的孤儿单据。
 */
class SalesOrderClosingGuardTest
{
    @Test
    void postDeliveryRejectsCancelledOrder()
    {
        SalesDeliveryServiceImpl service = new SalesDeliveryServiceImpl();
        SalesDeliveryMapper deliveryMapper = mock(SalesDeliveryMapper.class);
        SalesOrderMapper orderMapper = mock(SalesOrderMapper.class);
        IInventoryIssueService issueService = mock(IInventoryIssueService.class);
        inject(service, "deliveryMapper", deliveryMapper);
        inject(service, "orderMapper", orderMapper);
        inject(service, "issueService", issueService);
        SalesDelivery delivery = new SalesDelivery();
        delivery.setId(7L);
        delivery.setOrderId(1L);
        delivery.setDeliveryStatus("DRAFT");
        SalesOrder order = new SalesOrder();
        order.setId(1L);
        order.setOrderNo("SO-2026-001");
        order.setOrderStatus("CANCELLED");
        when(deliveryMapper.selectByIdForUpdate(7L)).thenReturn(delivery);
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.postDelivery(7L, "tester"));

        assertTrue(ex.getMessage().contains("不允许发货"), ex.getMessage());
        verifyNoInteractions(issueService);
    }

    @Test
    void cancelOrderCancelsDraftDeliveries()
    {
        SalesOrderServiceImpl service = new SalesOrderServiceImpl();
        SalesOrderMapper orderMapper = mock(SalesOrderMapper.class);
        SalesOrderLineMapper lineMapper = mock(SalesOrderLineMapper.class);
        SalesDeliveryMapper deliveryMapper = mock(SalesDeliveryMapper.class);
        InventoryReservationMapper reservationMapper = mock(InventoryReservationMapper.class);
        inject(service, "orderMapper", orderMapper);
        inject(service, "lineMapper", lineMapper);
        inject(service, "deliveryMapper", deliveryMapper);
        inject(service, "reservationMapper", reservationMapper);
        SalesOrder order = new SalesOrder();
        order.setId(1L);
        order.setOrderNo("SO-2026-001");
        order.setOrderStatus("APPROVED");
        SalesDelivery draft = new SalesDelivery();
        draft.setId(7L);
        draft.setOrderId(1L);
        draft.setDeliveryNo("DN-2026-001");
        draft.setDeliveryStatus("DRAFT");
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        when(lineMapper.selectList(any())).thenReturn(List.of());
        when(deliveryMapper.selectList(any())).thenReturn(List.of(draft));
        when(reservationMapper.selectList(any())).thenReturn(List.of());

        service.cancelOrder(1L, "tester");

        ArgumentCaptor<SalesDelivery> captor = ArgumentCaptor.forClass(SalesDelivery.class);
        verify(deliveryMapper).update(captor.capture(), any());
        assertEquals("CANCELLED", captor.getValue().getDeliveryStatus());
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
}
