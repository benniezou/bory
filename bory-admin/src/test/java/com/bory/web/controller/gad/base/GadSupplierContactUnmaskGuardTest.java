package com.bory.web.controller.gad.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.gad.base.supplier.constants.SupplierPermissions;
import com.bory.gad.base.supplier.service.ISupplierContactService;
import com.bory.gad.base.supplier.vo.SupplierContactVO;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * N-157：GAD 供应商联系人 2 个 `recordPlaintextView` 调用点（list、detail）的回归守卫——
 * 无 unmask 权限必须 403 且不触发服务与审计；授权明文查看必须落审计且带上查询上下文；
 * detail 查无此行不落审计（与 legacy `SupplierContactController` 同口径）。
 */
class GadSupplierContactUnmaskGuardTest
{
    private static final long SUPPLIER_ID = 3001L;

    private static final long CONTACT_ID = 4004L;

    private ISupplierContactService contactService;

    private SensitiveDataAudit sensitiveDataAudit;

    private GadSupplierContactController controller;

    @BeforeEach
    void setUp()
    {
        contactService = mock(ISupplierContactService.class);
        sensitiveDataAudit = mock(SensitiveDataAudit.class);
        controller = new GadSupplierContactController(contactService, sensitiveDataAudit);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(Set.of(SupplierPermissions.CONTACT_LIST));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.list(SUPPLIER_ID, 1));

        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verifyNoInteractions(contactService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void listUnmaskWithPermissionWritesAudit()
    {
        loginAs(Set.of(SupplierPermissions.CONTACT_LIST, SupplierPermissions.CONTACT_UNMASK));
        when(contactService.list(SUPPLIER_ID, true)).thenReturn(List.of(new SupplierContactVO()));

        AjaxResult result = controller.list(SUPPLIER_ID, 1);

        assertTrue(result.isSuccess());
        verify(contactService).list(SUPPLIER_ID, true);
        verify(sensitiveDataAudit).recordPlaintextView(
                eq("GAD供应商联系人明文查看"),
                contains("GadSupplierContactController.list()"),
                eq(Map.of("supplierId", SUPPLIER_ID, "fields", List.of("mobile", "email"))));
    }

    @Test
    void listDefaultStaysMaskedWithoutAudit()
    {
        loginAs(Set.of(SupplierPermissions.CONTACT_LIST));
        when(contactService.list(SUPPLIER_ID, false)).thenReturn(List.of(new SupplierContactVO()));

        controller.list(SUPPLIER_ID, 0);

        verify(contactService).list(SUPPLIER_ID, false);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(Set.of(SupplierPermissions.CONTACT_LIST));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> controller.detail(SUPPLIER_ID, CONTACT_ID, 1));

        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verifyNoInteractions(contactService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithPermissionWritesAudit()
    {
        loginAs(Set.of(SupplierPermissions.CONTACT_LIST, SupplierPermissions.CONTACT_UNMASK));
        when(contactService.detail(SUPPLIER_ID, CONTACT_ID, true)).thenReturn(new SupplierContactVO());

        controller.detail(SUPPLIER_ID, CONTACT_ID, 1);

        verify(sensitiveDataAudit).recordPlaintextView(
                eq("GAD供应商联系人明文查看"),
                contains("GadSupplierContactController.detail()"),
                eq(Map.of("supplierId", SUPPLIER_ID, "contactId", CONTACT_ID,
                        "fields", List.of("mobile", "email"))));
    }

    @Test
    void detailMissingContactSkipsAudit()
    {
        loginAs(Set.of(SupplierPermissions.CONTACT_LIST, SupplierPermissions.CONTACT_UNMASK));
        when(contactService.detail(anyLong(), anyLong(), eq(true))).thenReturn(null);

        controller.detail(SUPPLIER_ID, CONTACT_ID, 1);

        verify(sensitiveDataAudit, never()).recordPlaintextView(anyString(), anyString(), anyMap());
    }

    private void loginAs(Set<String> permissions)
    {
        User user = new User();
        user.setUserId(9L);
        user.setUserName("operator");
        LoginUser loginUser = new LoginUser(9L, 100L, user, permissions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
