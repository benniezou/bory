package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Set;

import com.bory.common.core.domain.entity.User;
import com.bory.common.core.domain.model.LoginUser;
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.Customer;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerOwnerService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerServiceImplOwnershipGuardTest
{
    private CustomerMapper customerMapper;

    private ICustomerOwnerService ownerService;

    private CustomerServiceImpl service;

    @BeforeEach
    void setUp()
    {
        customerMapper = mock(CustomerMapper.class);
        ownerService = mock(ICustomerOwnerService.class);
        service = new CustomerServiceImpl();
        inject("customerMapper", customerMapper);
        inject("ownerService", ownerService);
        inject("changeLogService", mock(ICustomerChangeLogService.class));
        loginAs(99L);
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updateRejectsOwnerChange()
    {
        when(customerMapper.selectById(1L)).thenReturn(existing());

        Customer submit = new Customer();
        submit.setId(1L);
        submit.setOwnerUserId(10L);

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateCustomer(submit));

        assertTrue(ex.getMessage().contains("分配功能"));
        verifyNoInteractions(ownerService);
        verify(customerMapper, never()).updateById(any(Customer.class));
    }

    @Test
    void updateRejectsPoolStatusChange()
    {
        when(customerMapper.selectById(1L)).thenReturn(existing());

        Customer submit = new Customer();
        submit.setId(1L);
        submit.setPoolStatus("2");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.updateCustomer(submit));

        assertTrue(ex.getMessage().contains("分配功能"));
        verifyNoInteractions(ownerService);
        verify(customerMapper, never()).updateById(any(Customer.class));
    }

    @Test
    void updateStripsOwnershipFieldsWhenUnchanged()
    {
        when(customerMapper.selectById(1L)).thenReturn(existing());
        when(customerMapper.updateById(any(Customer.class))).thenReturn(1);

        Customer submit = new Customer();
        submit.setId(1L);
        submit.setShortName("简称");
        submit.setOwnerUserId(9L);
        submit.setPoolStatus("1");

        assertEquals(1, service.updateCustomer(submit));

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerMapper).updateById(captor.capture());
        assertNull(captor.getValue().getOwnerUserId());
        assertNull(captor.getValue().getPoolStatus());
        verifyNoInteractions(ownerService);
    }

    @Test
    void updateAllowsPlainFieldEdit()
    {
        when(customerMapper.selectById(1L)).thenReturn(existing());
        when(customerMapper.updateById(any(Customer.class))).thenReturn(1);

        Customer submit = new Customer();
        submit.setId(1L);
        submit.setShortName("新简称");

        assertEquals(1, service.updateCustomer(submit));

        ArgumentCaptor<Customer> captor = ArgumentCaptor.forClass(Customer.class);
        verify(customerMapper).updateById(captor.capture());
        assertEquals("新简称", captor.getValue().getShortName());
        assertNull(captor.getValue().getOwnerUserId());
        assertNull(captor.getValue().getPoolStatus());
    }

    private Customer existing()
    {
        Customer customer = new Customer();
        customer.setId(1L);
        customer.setCustomerCode("C001");
        customer.setCustomerName("测试客户");
        customer.setOwnerUserId(9L);
        customer.setPoolStatus("1");
        return customer;
    }

    private void inject(String field, Object value)
    {
        try
        {
            Field f = CustomerServiceImpl.class.getDeclaredField(field);
            f.setAccessible(true);
            f.set(service, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new IllegalStateException(e);
        }
    }

    private void loginAs(long userId)
    {
        User user = new User();
        user.setUserId(userId);
        user.setUserName("operator" + userId);
        user.setCnName("操作员");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new LoginUser(userId, 100L, user, Set.of()), null));
    }
}
