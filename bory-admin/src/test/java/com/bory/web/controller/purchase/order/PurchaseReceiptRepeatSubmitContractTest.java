package com.bory.web.controller.purchase.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.purchase.domain.PurchaseReceipt;
import org.junit.jupiter.api.Test;

/**
 * 收货建单重复提交契约（BORY-12-0145）：新增即确认入库，add 端点必须挂
 * {@link RepeatSubmit} 拦截窗口内相同请求；查询/作废端点不挂。
 */
class PurchaseReceiptRepeatSubmitContractTest
{
    @Test
    void addEndpointGuardsRepeatSubmission() throws Exception
    {
        Method add = PurchaseReceiptController.class.getMethod("add", PurchaseReceipt.class);
        RepeatSubmit repeatSubmit = add.getAnnotation(RepeatSubmit.class);
        assertNotNull(repeatSubmit, "收货建单须挂 @RepeatSubmit 防重复提交");
        assertEquals(5000, repeatSubmit.interval());
        assertTrue(repeatSubmit.message().contains("重复提交"));
    }

    @Test
    void readAndCancelEndpointsNotAffected() throws Exception
    {
        assertNull(PurchaseReceiptController.class.getMethod("list", PurchaseReceipt.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(PurchaseReceiptController.class.getMethod("cancel", Long.class)
                .getAnnotation(RepeatSubmit.class));
    }
}
