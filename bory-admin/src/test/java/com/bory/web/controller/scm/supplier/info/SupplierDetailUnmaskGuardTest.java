package com.bory.web.controller.scm.supplier.info;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.domain.Supplier;
import com.bory.scm.supplier.service.ISupplierService;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * P4-050：供应商详情聚合的联系人明文必须持有 supplier:contact:unmask，
 * 无权限 403 且不触发服务与审计；授权明文查看落读审计；默认请求走掩码分支。
 */
class SupplierDetailUnmaskGuardTest
{
    private ISupplierService supplierService;

    private SensitiveDataAudit sensitiveDataAudit;

    private SupplierController controller;

    @BeforeEach
    void setUp()
    {
        supplierService = mock(ISupplierService.class);
        sensitiveDataAudit = mock(SensitiveDataAudit.class);
        controller = new SupplierController();
        ReflectionTestUtils.setField(controller, "supplierService", supplierService);
        ReflectionTestUtils.setField(controller, "sensitiveDataAudit", sensitiveDataAudit);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void detailUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(2L, Set.of("supplier:info:query"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.getInfo(9L, 1));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(supplierService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithPermissionWritesAudit()
    {
        loginAs(2L, Set.of("supplier:info:query", "supplier:contact:unmask"));
        Supplier supplier = new Supplier();
        supplier.setId(9L);
        when(supplierService.selectSupplierDetailById(9L, true)).thenReturn(supplier);

        controller.getInfo(9L, 1);

        verify(sensitiveDataAudit).recordPlaintextView(
                eq("供应商联系人明文查看"),
                contains("SupplierController.getInfo"),
                eq(Map.of("supplierId", 9L, "fields", List.of("contacts.mobile", "contacts.email"))));
    }

    @Test
    void detailDefaultStaysMaskedWithoutAudit()
    {
        loginAs(2L, Set.of("supplier:info:query"));
        when(supplierService.selectSupplierDetailById(9L, false)).thenReturn(new Supplier());

        controller.getInfo(9L, 0);

        verify(supplierService).selectSupplierDetailById(9L, false);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void missingSupplierSkipsAudit()
    {
        loginAs(2L, Set.of("supplier:info:query", "supplier:contact:unmask"));
        when(supplierService.selectSupplierDetailById(9L, true)).thenReturn(null);

        controller.getInfo(9L, 1);

        verify(sensitiveDataAudit, never()).recordPlaintextView(anyString(), anyString(), anyMap());
    }

    private void loginAs(long userId, Set<String> permissions)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        LoginUser loginUser = new LoginUser(userId, 100L, user, permissions);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null));
    }
}
