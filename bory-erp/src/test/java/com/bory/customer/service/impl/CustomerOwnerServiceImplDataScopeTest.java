package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.CustomerOwner;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.mapper.CustomerOwnerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import com.bory.system.mapper.UserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerOwnerServiceImplDataScopeTest
{
    private CustomerOwnerMapper ownerMapper;

    private CustomerMapper customerMapper;

    private UserMapper sysUserMapper;

    private CustomerOwnerServiceImpl service;

    @BeforeEach
    void setUp()
    {
        ownerMapper = mock(CustomerOwnerMapper.class);
        customerMapper = mock(CustomerMapper.class);
        sysUserMapper = mock(UserMapper.class);
        service = new CustomerOwnerServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "ownerMapper", ownerMapper);
        CustomerDataScopeTestSupport.inject(service, "customerMapper", customerMapper);
        CustomerDataScopeTestSupport.inject(service, "sysUserMapper", sysUserMapper);
        CustomerDataScopeTestSupport.inject(service, "changeLogService", mock(ICustomerChangeLogService.class));
        CustomerDataScopeTestSupport.login(7L, "salesperson");
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void historyBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectOwnerHistory(5L)).getCode());
        verify(ownerMapper, never()).selectList(any());
    }

    @Test
    void assignBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.assignOwner(5L, null, null, "回收")).getCode());
        verify(sysUserMapper, never()).selectById(any());
        verify(ownerMapper, never()).insert(any(CustomerOwner.class));
    }
}
