package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;

import com.bory.common.exception.ServiceException;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.mapper.StockReceiptMapper;
import com.bory.inventory.service.IInventoryPostingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * B9 批 8（BORY-12-0161）：其它入库单（STOCK_RECEIPT）红冲状态机。
 * 仅 POSTED 可红冲、REVERSED 幂等返回 0、其余状态一律拒绝；
 * 必须先锁单再判状态，红冲走引擎 STOCK_RECEIPT 通道并把主档置 REVERSED。
 */
@ExtendWith(MockitoExtension.class)
class StockReceiptReverseReceiptTest
{
    private static final Long RECEIPT_ID = 3001L;
    private static final String OPERATOR = "tester";

    @Mock
    private StockReceiptMapper receiptMapper;
    @Mock
    private IInventoryPostingService postingService;

    @InjectMocks
    private StockReceiptServiceImpl receiptService;

    @Test
    void postedReverseCallsEngineWithStockReceiptTypeAndMarksReversed()
    {
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(receipt("POSTED", "入库时备注"));
        when(postingService.reverseInbound("STOCK_RECEIPT", RECEIPT_ID, OPERATOR)).thenReturn(2);

        int written = receiptService.reverseReceipt(RECEIPT_ID, OPERATOR);

        assertEquals(2, written);
        verify(postingService).reverseInbound("STOCK_RECEIPT", RECEIPT_ID, OPERATOR);
        ArgumentCaptor<StockReceipt> captor = ArgumentCaptor.forClass(StockReceipt.class);
        verify(receiptMapper).updateById(captor.capture());
        StockReceipt update = captor.getValue();
        assertEquals(RECEIPT_ID, update.getId());
        assertEquals("REVERSED", update.getDocStatus());
        assertEquals(OPERATOR, update.getUpdateBy());
        // 审计留痕落在既有 remark 列，且保留原备注
        assertTrue(update.getRemark() != null && update.getRemark().contains("红冲"), update.getRemark());
        assertTrue(update.getRemark().startsWith("入库时备注"), update.getRemark());
        // 过账审计列不得被红冲改写
        org.junit.jupiter.api.Assertions.assertNull(update.getPostedBy());
        org.junit.jupiter.api.Assertions.assertNull(update.getPostedTime());
    }

    @Test
    void alreadyReversedIsIdempotentWithoutEngineOrWrite()
    {
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(receipt("REVERSED", null));

        assertEquals(0, receiptService.reverseReceipt(RECEIPT_ID, OPERATOR));

        verifyNoInteractions(postingService);
        verify(receiptMapper, never()).updateById(any(StockReceipt.class));
    }

    @Test
    void nonPostedStatusesAreRejectedWithoutReverse()
    {
        for (String status : new String[] {"DRAFT", "PENDING_AUDIT", "AUDITED", "CANCELLED"})
        {
            when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(receipt(status, null));

            ServiceException ex = assertThrows(ServiceException.class,
                    () -> receiptService.reverseReceipt(RECEIPT_ID, OPERATOR));

            assertTrue(ex.getMessage().contains("仅已过账"), status + " → " + ex.getMessage());
        }
        verifyNoInteractions(postingService);
        verify(receiptMapper, never()).updateById(any(StockReceipt.class));
    }

    @Test
    void missingReceiptRejected()
    {
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(null);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> receiptService.reverseReceipt(RECEIPT_ID, OPERATOR));
        assertTrue(ex.getMessage().contains("不存在"));
        verifyNoInteractions(postingService);
    }

    @Test
    void receiptIsLockedBeforeStatusCheckAndUpdate()
    {
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(receipt("POSTED", null));
        when(postingService.reverseInbound(anyString(), anyLong(), anyString())).thenReturn(1);

        receiptService.reverseReceipt(RECEIPT_ID, OPERATOR);

        InOrder order = inOrder(receiptMapper, postingService);
        order.verify(receiptMapper).selectByIdForUpdate(RECEIPT_ID);
        order.verify(postingService).reverseInbound("STOCK_RECEIPT", RECEIPT_ID, OPERATOR);
        order.verify(receiptMapper).updateById(any(StockReceipt.class));
    }

    @Test
    void engineFailurePropagatesAndStatusNotWritten()
    {
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(receipt("POSTED", null));
        when(postingService.reverseInbound("STOCK_RECEIPT", RECEIPT_ID, OPERATOR))
                .thenThrow(new ServiceException("结存不足无法冲销"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> receiptService.reverseReceipt(RECEIPT_ID, OPERATOR));

        assertTrue(ex.getMessage().contains("结存不足"));
        verify(receiptMapper, never()).updateById(any(StockReceipt.class));
    }

    @Test
    void zeroWrittenStillConcludesReversedForLegacyPosting()
    {
        // 引擎重放/无流水兜底返回 0：主档仍须置 REVERSED，避免单据卡在 POSTED 死状态
        when(receiptMapper.selectByIdForUpdate(RECEIPT_ID)).thenReturn(receipt("POSTED", null));
        when(postingService.reverseInbound("STOCK_RECEIPT", RECEIPT_ID, OPERATOR)).thenReturn(0);

        assertEquals(0, receiptService.reverseReceipt(RECEIPT_ID, OPERATOR));

        ArgumentCaptor<StockReceipt> captor = ArgumentCaptor.forClass(StockReceipt.class);
        verify(receiptMapper).updateById(captor.capture());
        assertEquals("REVERSED", captor.getValue().getDocStatus());
    }

    private static StockReceipt receipt(String status, String remark)
    {
        StockReceipt receipt = new StockReceipt();
        receipt.setId(RECEIPT_ID);
        receipt.setReceiptNo("RK-2026-001");
        receipt.setReceiptType("OTHER");
        receipt.setDocStatus(status);
        receipt.setTotalQty(new BigDecimal("5"));
        receipt.setRemark(remark);
        return receipt;
    }
}
