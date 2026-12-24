package com.bory.web.controller.inv.operation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;

import com.bory.common.annotation.Log;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.enums.BusinessType;
import com.bory.inventory.service.IInventoryIssueService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * 出库单红冲端点契约（BORY-12-0178）：生产领料已过账后界面必须有一个撤销入口。
 * 端点复用既有作废权限串 inventory:issue:cancel（不新增菜单/权限 DML），
 * 挂写操作审计，且只把红冲动作委托给库存侧入口 reverseIssueFromInventory
 * （台账联动在 service 层同事务完成；销售出库单由该入口拒绝，须走发货单红冲）。
 */
class InventoryIssueReverseEndpointContractTest
{
    @Test
    void reverseEndpointExistsWithPostMapping() throws Exception
    {
        Method reverse = InventoryIssueController.class.getMethod("reverse", Long.class);
        PostMapping mapping = reverse.getAnnotation(PostMapping.class);
        assertNotNull(mapping, "红冲须暴露为 POST /inv/issue/{id}/reverse，与过账端点同风格");
        assertEquals(1, mapping.value().length);
        assertEquals("/{id}/reverse", mapping.value()[0]);
    }

    @Test
    void reverseEndpointReusesExistingPermissionAndAudits() throws Exception
    {
        Method reverse = InventoryIssueController.class.getMethod("reverse", Long.class);
        PreAuthorize preAuthorize = reverse.getAnnotation(PreAuthorize.class);
        assertNotNull(preAuthorize, "红冲端点必须鉴权");
        assertEquals("@ss.hasPermi('inventory:issue:cancel')", preAuthorize.value(),
                "必须复用 sys_menu 已启用的作废权限串，禁止新增权限 DML");

        Log log = reverse.getAnnotation(Log.class);
        assertNotNull(log, "红冲属库存写操作，必须落操作日志");
        assertEquals("仓库出库", log.title());
        assertEquals(BusinessType.UPDATE, log.businessType());
    }

    @Test
    void reverseDelegatesToServiceWithCurrentUser()
    {
        IInventoryIssueService service = mock(IInventoryIssueService.class);
        InventoryIssueController controller = new InventoryIssueController()
        {
            @Override
            public String getUsername()
            {
                return "tester";
            }
        };
        ReflectionTestUtils.setField(controller, "inventoryIssueService", service);
        when(service.reverseIssueFromInventory(9001L, "tester")).thenReturn(3);

        AjaxResult response = controller.reverse(9001L);

        verify(service, times(1)).reverseIssueFromInventory(9001L, "tester");
        verify(service, never()).reverseIssue(anyLong(), anyString());
        assertEquals(3, response.get(AjaxResult.DATA_TAG));
        assertTrue(String.valueOf(response.get(AjaxResult.MSG_TAG)).contains("红冲"));
    }
}
