package com.bory.web.controller.inv.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.util.Arrays;

import com.bory.common.annotation.Log;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.service.IStockReceiptService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

/**
 * 入库单红冲端点契约（BORY-12-0161）：/inv/receipt/{id}/reverse 必须存在、
 * 注解风格照抄同文件既有写端点，权限串复用 sys_menu 已启用的既有条目
 * inventory:receipt:cancel（红冲是已过账单据的作废出口），零新增 DML。
 */
class InventoryReceiptReverseEndpointContractTest
{
    @Test
    void reverseEndpointExistsWithPostStyleMapping() throws Exception
    {
        Method reverse = InventoryReceiptController.class.getMethod("reverse", Long.class);

        PostMapping post = reverse.getAnnotation(PostMapping.class);
        assertNotNull(post, "红冲为状态推进写操作，须走 POST /{id}/reverse（对齐 post/audit 端点风格）");
        assertTrue(Arrays.asList(post.value()).contains("/{id}/reverse"),
                "红冲端点路径须为 /{id}/reverse：" + Arrays.toString(post.value()));

        Log log = reverse.getAnnotation(Log.class);
        assertNotNull(log, "写端点必须留操作日志");
        assertEquals("仓库入库", log.title());
        assertEquals(BusinessType.UPDATE, log.businessType());
    }

    @Test
    void reverseEndpointReusesExistingPermissionString() throws Exception
    {
        Method reverse = InventoryReceiptController.class.getMethod("reverse", Long.class);

        PreAuthorize preAuthorize = reverse.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize);
        // sys_menu 3137 inventory:receipt:cancel（visible=0 显示、status=0 启用），红冲复用作废权限域
        assertEquals("@ss.hasPermi('inventory:receipt:cancel')", preAuthorize.value());
    }

    @Test
    void reverseDelegatesToServiceAndReturnsWrittenCount()
    {
        IStockReceiptService service = mock(IStockReceiptService.class);
        InventoryReceiptController controller = spy(new InventoryReceiptController());
        ReflectionTestUtils.setField(controller, "stockReceiptService", service);
        doReturn("tester").when(controller).getUsername();
        when(service.reverseReceipt(9L, "tester")).thenReturn(3);

        AjaxResult response = controller.reverse(9L);

        verify(service).reverseReceipt(9L, "tester");
        assertEquals("红冲成功", response.get(AjaxResult.MSG_TAG));
        assertEquals(3, response.get(AjaxResult.DATA_TAG));
    }

    @Test
    void cancelEndpointRemainsUnchangedSemantics() throws Exception
    {
        Method cancel = InventoryReceiptController.class.getMethod("cancel", Long.class);
        assertNotNull(cancel.getAnnotation(PutMapping.class), "作废仍是 PUT /cancel/{id}，与红冲分通道");
        assertTrue(cancel.getParameters()[0].isAnnotationPresent(PathVariable.class));
    }
}
