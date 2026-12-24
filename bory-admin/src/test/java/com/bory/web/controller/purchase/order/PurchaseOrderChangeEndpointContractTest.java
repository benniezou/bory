package com.bory.web.controller.purchase.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;

import com.bory.common.annotation.RepeatSubmit;
import com.bory.purchase.domain.dto.PurchaseApprovalDTO;
import com.bory.purchase.domain.dto.PurchaseOrderChangeDTO;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * 采购订单变更端点契约（Q069 / BORY-12-0144）：
 * 提交/审批/驳回写端点必须挂 @RepeatSubmit 防重复提交并按模块既有权限命名，
 * 变更历史/详情查询端点不挂重复提交。
 */
class PurchaseOrderChangeEndpointContractTest
{
    @Test
    void writeEndpointsGuardRepeatSubmissionAndPermissions() throws Exception
    {
        Method submit = PurchaseOrderController.class.getMethod("submitChange", PurchaseOrderChangeDTO.class);
        assertGuarded(submit, "purchase:order:change", "重复提交");

        Method approve = PurchaseOrderController.class.getMethod("approveChange", Long.class, PurchaseApprovalDTO.class);
        assertGuarded(approve, "purchase:order:approve", "重复提交");

        Method reject = PurchaseOrderController.class.getMethod("rejectChange", Long.class, PurchaseApprovalDTO.class);
        assertGuarded(reject, "purchase:order:reject", "重复提交");
    }

    @Test
    void readEndpointsRequireQueryPermissionAndNoRepeatSubmit() throws Exception
    {
        Method records = PurchaseOrderController.class.getMethod("changeRecords", Long.class);
        assertNull(records.getAnnotation(RepeatSubmit.class));
        assertEquals("@ss.hasPermi('purchase:order:query')",
                records.getAnnotation(PreAuthorize.class).value());

        Method info = PurchaseOrderController.class.getMethod("changeInfo", Long.class);
        assertNull(info.getAnnotation(RepeatSubmit.class));
        assertEquals("@ss.hasPermi('purchase:order:query')",
                info.getAnnotation(PreAuthorize.class).value());
    }

    private void assertGuarded(Method method, String perm, String messagePart)
    {
        RepeatSubmit repeatSubmit = method.getAnnotation(RepeatSubmit.class);
        assertNotNull(repeatSubmit, method.getName() + " 须挂 @RepeatSubmit 防重复提交");
        assertEquals(5000, repeatSubmit.interval());
        assertTrue(repeatSubmit.message().contains(messagePart), repeatSubmit.message());
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, method.getName() + " 须声明权限");
        assertEquals("@ss.hasPermi('" + perm + "')", preAuthorize.value());
    }
}
