package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.List;

import com.bory.inventory.service.IInventoryPostingService;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseReceipt;
import com.bory.purchase.domain.PurchaseReceiptItem;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import com.bory.purchase.mapper.PurchaseReceiptMapper;
import com.bory.purchase.service.IPurchaseOrderService;
import org.junit.jupiter.api.Test;

/**
 * 采购收货请求级幂等（SM-5.7-001 / SM-5.12-004）：同一 requestId 重试返回首次生成的收货单，
 * 不再锁单、回写或二次入库。
 */
class PurchaseReceiptIdempotencyTest
{
    @Test
    void duplicateRequestIdReturnsExistingReceiptWithoutSideEffects()
    {
        PurchaseReceiptServiceImpl service = new PurchaseReceiptServiceImpl();
        PurchaseReceiptMapper receiptMapper = mock(PurchaseReceiptMapper.class);
        PurchaseOrderMapper orderMapper = mock(PurchaseOrderMapper.class);
        IPurchaseOrderService orderService = mock(IPurchaseOrderService.class);
        IInventoryPostingService postingService = mock(IInventoryPostingService.class);
        inject(service, "purchaseReceiptMapper", receiptMapper);
        inject(service, "purchaseOrderMapper", orderMapper);
        inject(service, "purchaseOrderService", orderService);
        inject(service, "inventoryPostingService", postingService);

        PurchaseOrder order = new PurchaseOrder();
        order.setId(1L);
        order.setPoNo("PO-2026-001");
        order.setAuditStatus("2");
        order.setPoStatus("1");
        when(orderMapper.selectByIdForUpdate(1L)).thenReturn(order);
        PurchaseReceipt existing = new PurchaseReceipt();
        existing.setId(99L);
        existing.setRequestId("req-1001");
        when(receiptMapper.selectOne(any())).thenReturn(existing);

        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setPoId(1L);
        receipt.setRequestId(" req-1001 ");
        PurchaseReceiptItem item = new PurchaseReceiptItem();
        item.setPoItemId(10L);
        receipt.setItems(List.of(item));

        Long result = service.createReceipt(receipt);

        assertEquals(99L, result);
        verifyNoInteractions(orderService, postingService);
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
