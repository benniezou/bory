package com.bory.web.controller.scm.supplier.master;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import com.bory.scm.supplier.master.service.IScmSupplierContactService;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * N-157：SCM G01 供应商联系人 2 个 `recordPlaintextView` 调用点（list、getInfo）的回归守卫。
 * 与 legacy `SupplierContactController` 的口径差异一并钉住：本类 getInfo 即使查无此行也落审计
 * （legacy 在 null 时跳过），因此这里断言"仍落审计"而不是"跳过"。
 */
class ScmSupplierContactUnmaskGuardTest
{
    private static final long SUPPLIER_ID = 5005L;

    private static final long CONTACT_ID = 6006L;

    private IScmSupplierContactService contactService;

    private SensitiveDataAudit sensitiveDataAudit;

    private ScmSupplierContactController controller;

    @BeforeEach
    void setUp()
    {
        contactService = mock(IScmSupplierContactService.class);
        sensitiveDataAudit = mock(SensitiveDataAudit.class);
        controller = new ScmSupplierContactController(contactService, sensitiveDataAudit);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(Set.of("supplier:contact:list"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.list(SUPPLIER_ID, 1));

        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verifyNoInteractions(contactService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void listUnmaskWithPermissionWritesAudit()
    {
        loginAs(Set.of("supplier:contact:list", "supplier:contact:unmask"));
        when(contactService.listBySupplier(SUPPLIER_ID, true)).thenReturn(List.of());

        AjaxResult result = controller.list(SUPPLIER_ID, 1);

        assertTrue(result.isSuccess());
        verify(contactService).listBySupplier(SUPPLIER_ID, true);
        verify(sensitiveDataAudit).recordPlaintextView(
                eq("供应商联系人明文查看"),
                contains("ScmSupplierContactController.list()"),
                eq(Map.of("supplierId", SUPPLIER_ID,
                        "fields", List.of("contacts.mobile", "contacts.email"))));
    }

    @Test
    void listDefaultStaysMaskedWithoutAudit()
    {
        loginAs(Set.of("supplier:contact:list"));
        when(contactService.listBySupplier(SUPPLIER_ID, false)).thenReturn(List.of());

        controller.list(SUPPLIER_ID, 0);

        verify(contactService).listBySupplier(SUPPLIER_ID, false);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void getInfoUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(Set.of("supplier:contact:query"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.getInfo(CONTACT_ID, 1));

        assertEquals(HttpStatus.FORBIDDEN, ex.getCode());
        verifyNoInteractions(contactService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void getInfoUnmaskWithoutRowStillWritesAudit()
    {
        loginAs(Set.of("supplier:contact:query", "supplier:contact:unmask"));
        when(contactService.detail(CONTACT_ID, true)).thenReturn(null);

        controller.getInfo(CONTACT_ID, 1);

        verify(sensitiveDataAudit).recordPlaintextView(
                eq("供应商联系人明文查看"),
                contains("ScmSupplierContactController.getInfo()"),
                eq(Map.of("contactId", CONTACT_ID,
                        "fields", List.of("contacts.mobile", "contacts.email"))));
    }

    @Test
    void getInfoDefaultStaysMaskedWithoutAudit()
    {
        loginAs(Set.of("supplier:contact:query"));
        when(contactService.detail(CONTACT_ID, false)).thenReturn(null);

        controller.getInfo(CONTACT_ID, 0);

        verify(contactService).detail(CONTACT_ID, false);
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
