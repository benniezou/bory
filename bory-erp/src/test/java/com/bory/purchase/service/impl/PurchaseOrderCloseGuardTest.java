package com.bory.purchase.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.common.exception.ServiceException;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.mapper.PurchaseApprovalRecordMapper;
import com.bory.purchase.mapper.PurchaseOrderMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 采购关闭语义（BORY-12-0143）：关闭 = 终止未执行完的订单（含审批后取消），
 * 仅已生效且执行中（待执行/部分到货）允许；已完成/草稿/已驳回拒绝；已关闭幂等。
 */
@ExtendWith(MockitoExtension.class)
class PurchaseOrderCloseGuardTest
{
    @Mock
    private PurchaseOrderMapper purchaseOrderMapper;

    @Mock
    private PurchaseApprovalRecordMapper approvalRecordMapper;

    @InjectMocks
    private PurchaseOrderServiceImpl orderService;

    private PurchaseOrder order(Long id, String auditStatus, String poStatus)
    {
        PurchaseOrder order = new PurchaseOrder();
        order.setId(id);
        order.setAuditStatus(auditStatus);
        order.setPoStatus(poStatus);
        return order;
    }

    private void assertRejected(String auditStatus, String poStatus, String expectedMessage)
    {
        when(purchaseOrderMapper.selectByIdForUpdate(9L)).thenReturn(order(9L, auditStatus, poStatus));
        ServiceException ex = assertThrows(ServiceException.class, () -> orderService.closeOrder(9L));
        assertTrue(ex.getMessage().contains(expectedMessage), ex.getMessage());
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }

    @Test
    void draftCloseRejected()
    {
        assertRejected("0", "0", "仅已生效的采购订单允许关闭");
    }

    @Test
    void rejectedCloseRejected()
    {
        assertRejected("3", "0", "仅已生效的采购订单允许关闭");
    }

    @Test
    void completedCloseRejected()
    {
        assertRejected("2", "2", "已完成");
    }

    @Test
    void partialCloseAllowed()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(9L)).thenReturn(order(9L, "2", "1"));
        when(purchaseOrderMapper.updateById(any(PurchaseOrder.class))).thenReturn(1);
        assertEquals(1, orderService.closeOrder(9L));
        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(purchaseOrderMapper).updateById(captor.capture());
        assertEquals("3", captor.getValue().getPoStatus());
    }

    @Test
    void closedIsIdempotent()
    {
        when(purchaseOrderMapper.selectByIdForUpdate(9L)).thenReturn(order(9L, "2", "3"));
        assertEquals(1, orderService.closeOrder(9L));
        verify(purchaseOrderMapper, never()).updateById(any(PurchaseOrder.class));
    }
}
