package com.bory.web.controller.customer.info;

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

import com.bory.common.core.domain.AjaxResult;
import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.Customer;
import com.bory.customer.service.ICustomerService;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * BORY-12-0362：客户详情 ?unmask=1 必须持有独立权限 customer:info:unmask，
 * 无权限一律 403 且不触发服务与审计；有权限的明文查看必须落一条读审计。
 */
class CustomerUnmaskGuardTest
{
    private ICustomerService customerService;

    private SensitiveDataAudit sensitiveDataAudit;

    private CustomerController controller;

    @BeforeEach
    void setUp()
    {
        customerService = mock(ICustomerService.class);
        sensitiveDataAudit = mock(SensitiveDataAudit.class);
        controller = new CustomerController();
        ReflectionTestUtils.setField(controller, "customerService", customerService);
        ReflectionTestUtils.setField(controller, "sensitiveDataAudit", sensitiveDataAudit);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void unmaskWithoutIndependentPermissionIsForbidden()
    {
        loginAs(2L, Set.of("customer:info:query"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.getInfo(1L, 1));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(customerService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void unmaskWithPermissionReturnsPlaintextAndWritesAudit()
    {
        loginAs(2L, Set.of("customer:info:query", "customer:info:unmask"));
        Customer detail = new Customer();
        detail.setId(1L);
        when(customerService.selectCustomerDetailById(1L, true)).thenReturn(detail);

        AjaxResult result = controller.getInfo(1L, 1);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(customerService).selectCustomerDetailById(1L, true);
        verify(sensitiveDataAudit).recordPlaintextView(
                eq("客户敏感信息明文查看"),
                contains("CustomerController.getInfo"),
                eq(Map.of("customerId", 1L, "fields",
                        List.of("contacts.mobile", "contacts.email", "addresses.receiverMobile"))));
    }

    @Test
    void defaultViewStaysMaskedWithoutAudit()
    {
        loginAs(2L, Set.of("customer:info:query"));
        when(customerService.selectCustomerDetailById(1L, false)).thenReturn(new Customer());

        AjaxResult result = controller.getInfo(1L, 0);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(customerService).selectCustomerDetailById(1L, false);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void missingCustomerSkipsAudit()
    {
        loginAs(2L, Set.of("customer:info:query", "customer:info:unmask"));
        when(customerService.selectCustomerDetailById(1L, true)).thenReturn(null);

        AjaxResult result = controller.getInfo(1L, 1);

        assertEquals(200, result.get(AjaxResult.CODE_TAG));
        verify(sensitiveDataAudit, never()).recordPlaintextView(
                anyString(), anyString(), anyMap());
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
