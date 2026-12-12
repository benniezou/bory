package com.bory.inventory.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;

import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.mapper.InventoryIssueMapper;
import com.bory.inventory.mapper.StockReceiptMapper;
import org.junit.jupiter.api.Test;

/**
 * 手工出入库请求级幂等（SM-5.7-004）：同一 requestId 重试返回首次生成的单据。
 */
class InventoryRequestIdempotencyTest
{
    @Test
    void duplicateStockReceiptRequestReturnsExistingDraft()
    {
        StockReceiptServiceImpl service = new StockReceiptServiceImpl();
        StockReceiptMapper mapper = mock(StockReceiptMapper.class);
        inject(service, "receiptMapper", mapper);
        StockReceipt existing = new StockReceipt();
        existing.setId(77L);
        existing.setRequestId("receipt-req-1");
        when(mapper.selectOne(any())).thenReturn(existing);
        StockReceipt receipt = new StockReceipt();
        receipt.setRequestId(" receipt-req-1 ");

        assertEquals(77L, service.createReceipt(receipt, "tester"));
    }

    @Test
    void duplicateIssueRequestReturnsExistingDraft()
    {
        InventoryIssueServiceImpl service = new InventoryIssueServiceImpl();
        InventoryIssueMapper mapper = mock(InventoryIssueMapper.class);
        inject(service, "issueMapper", mapper);
        InventoryIssue existing = new InventoryIssue();
        existing.setId(88L);
        existing.setRequestId("issue-req-1");
        when(mapper.selectOne(any())).thenReturn(existing);
        InventoryIssue issue = new InventoryIssue();
        issue.setRequestId("issue-req-1");

        assertEquals(88L, service.createIssue(issue, "tester"));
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
