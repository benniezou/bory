package com.bory.web.controller.production.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.mes.production.domain.ProductionOrder;
import com.bory.mes.production.domain.ProductionWorkReport;
import com.bory.mes.production.domain.dto.MoCompleteRequest;
import org.junit.jupiter.api.Test;

/**
 * 报工/完工重复提交契约（BORY-12-0177、BORY-12-0180）：report 与 complete 必须挂
 * {@link RepeatSubmit} 拦截窗口内相同请求；查询端点不挂。
 */
class ProductionOrderRepeatSubmitContractTest
{
    @Test
    void reportEndpointGuardsRepeatSubmission() throws Exception
    {
        Method report = ProductionOrderController.class.getMethod("report", ProductionWorkReport.class);
        RepeatSubmit repeatSubmit = report.getAnnotation(RepeatSubmit.class);
        assertNotNull(repeatSubmit, "工序报工须挂 @RepeatSubmit 防重复提交");
        assertEquals(5000, repeatSubmit.interval());
        assertTrue(repeatSubmit.message().contains("重复提交"));
    }

    @Test
    void completeEndpointGuardsRepeatSubmission() throws Exception
    {
        Method complete = ProductionOrderController.class.getMethod("complete", MoCompleteRequest.class);
        RepeatSubmit repeatSubmit = complete.getAnnotation(RepeatSubmit.class);
        assertNotNull(repeatSubmit, "工单完工须挂 @RepeatSubmit 防重复提交");
        assertEquals(5000, repeatSubmit.interval());
        assertTrue(repeatSubmit.message().contains("重复提交"));
    }

    @Test
    void readEndpointsNotAffected() throws Exception
    {
        assertNull(ProductionOrderController.class.getMethod("list", ProductionOrder.class)
                .getAnnotation(RepeatSubmit.class));
        assertNull(ProductionOrderController.class.getMethod("getInfo", Long.class)
                .getAnnotation(RepeatSubmit.class));
    }
}
