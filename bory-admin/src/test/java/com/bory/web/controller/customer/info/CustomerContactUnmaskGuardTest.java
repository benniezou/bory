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

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.core.page.TableDataInfo;
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.service.ICustomerContactService;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerContactUnmaskGuardTest
{
    private ICustomerContactService contactService;

    private SensitiveDataAudit sensitiveDataAudit;

    private CustomerContactController controller;

    @BeforeEach
    void setUp()
    {
        contactService = mock(ICustomerContactService.class);
        sensitiveDataAudit = mock(SensitiveDataAudit.class);
        controller = new CustomerContactController();
        ReflectionTestUtils.setField(controller, "contactService", contactService);
        ReflectionTestUtils.setField(controller, "sensitiveDataAudit", sensitiveDataAudit);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(2L, Set.of("customer:contact:list"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.list(5L, 1));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(contactService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void listUnmaskWithPermissionWritesAudit()
    {
        loginAs(2L, Set.of("customer:contact:list", "customer:info:unmask"));
        when(contactService.selectContactListByCustomerId(5L, true)).thenReturn(List.of(new CustomerContact()));

        TableDataInfo table = controller.list(5L, 1);

        assertEquals(200, table.getCode());
        verify(contactService).selectContactListByCustomerId(5L, true);
        verify(sensitiveDataAudit).recordPlaintextView(
                eq("客户联系人明文查看"),
                contains("CustomerContactController.list"),
                eq(Map.of("customerId", 5L, "fields", List.of("mobile", "email"))));
    }

    @Test
    void listDefaultStaysMaskedWithoutAudit()
    {
        loginAs(2L, Set.of("customer:contact:list"));
        when(contactService.selectContactListByCustomerId(5L, false)).thenReturn(List.of(new CustomerContact()));

        controller.list(5L, 0);

        verify(contactService).selectContactListByCustomerId(5L, false);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(2L, Set.of("customer:contact:query"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.getInfo(7L, 1));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(contactService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithPermissionWritesAudit()
    {
        loginAs(2L, Set.of("customer:contact:query", "customer:info:unmask"));
        CustomerContact contact = new CustomerContact();
        contact.setId(7L);
        when(contactService.selectContactById(7L, true)).thenReturn(contact);

        controller.getInfo(7L, 1);

        verify(sensitiveDataAudit).recordPlaintextView(
                eq("客户联系人明文查看"),
                contains("CustomerContactController.getInfo"),
                eq(Map.of("contactId", 7L, "fields", List.of("mobile", "email"))));
    }

    @Test
    void missingContactSkipsAudit()
    {
        loginAs(2L, Set.of("customer:contact:query", "customer:info:unmask"));
        when(contactService.selectContactById(7L, true)).thenReturn(null);

        controller.getInfo(7L, 1);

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
