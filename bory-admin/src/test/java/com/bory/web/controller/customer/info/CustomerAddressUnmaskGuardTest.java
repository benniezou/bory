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
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.service.ICustomerAddressService;
import com.bory.web.core.audit.SensitiveDataAudit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

class CustomerAddressUnmaskGuardTest
{
    private ICustomerAddressService addressService;

    private SensitiveDataAudit sensitiveDataAudit;

    private CustomerAddressController controller;

    @BeforeEach
    void setUp()
    {
        addressService = mock(ICustomerAddressService.class);
        sensitiveDataAudit = mock(SensitiveDataAudit.class);
        controller = new CustomerAddressController();
        ReflectionTestUtils.setField(controller, "addressService", addressService);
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
        loginAs(2L, Set.of("customer:address:list"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.list(5L, 1));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(addressService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void listUnmaskWithPermissionWritesAudit()
    {
        loginAs(2L, Set.of("customer:address:list", "customer:info:unmask"));
        when(addressService.selectAddressListByCustomerId(5L, true)).thenReturn(List.of(new CustomerAddress()));

        TableDataInfo table = controller.list(5L, 1);

        assertEquals(200, table.getCode());
        verify(addressService).selectAddressListByCustomerId(5L, true);
        verify(sensitiveDataAudit).recordPlaintextView(
                eq("客户地址明文查看"),
                contains("CustomerAddressController.list"),
                eq(Map.of("customerId", 5L, "fields", List.of("receiverMobile"))));
    }

    @Test
    void listDefaultStaysMaskedWithoutAudit()
    {
        loginAs(2L, Set.of("customer:address:list"));
        when(addressService.selectAddressListByCustomerId(5L, false)).thenReturn(List.of(new CustomerAddress()));

        controller.list(5L, 0);

        verify(addressService).selectAddressListByCustomerId(5L, false);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithoutPermissionIsForbidden()
    {
        loginAs(2L, Set.of("customer:address:query"));

        ServiceException ex = assertThrows(ServiceException.class, () -> controller.getInfo(7L, 1));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(addressService);
        verifyNoInteractions(sensitiveDataAudit);
    }

    @Test
    void detailUnmaskWithPermissionWritesAudit()
    {
        loginAs(2L, Set.of("customer:address:query", "customer:info:unmask"));
        CustomerAddress address = new CustomerAddress();
        address.setId(7L);
        when(addressService.selectAddressById(7L, true)).thenReturn(address);

        controller.getInfo(7L, 1);

        verify(sensitiveDataAudit).recordPlaintextView(
                eq("客户地址明文查看"),
                contains("CustomerAddressController.getInfo"),
                eq(Map.of("addressId", 7L, "fields", List.of("receiverMobile"))));
    }

    @Test
    void missingAddressSkipsAudit()
    {
        loginAs(2L, Set.of("customer:address:query", "customer:info:unmask"));
        when(addressService.selectAddressById(7L, true)).thenReturn(null);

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
