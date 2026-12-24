package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.CustomerTagRel;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.mapper.CustomerTagMapper;
import com.bory.customer.mapper.CustomerTagRelMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerTagServiceImplDataScopeTest
{
    private CustomerTagMapper tagMapper;

    private CustomerTagRelMapper tagRelMapper;

    private CustomerMapper customerMapper;

    private CustomerTagServiceImpl service;

    @BeforeEach
    void setUp()
    {
        tagMapper = mock(CustomerTagMapper.class);
        tagRelMapper = mock(CustomerTagRelMapper.class);
        customerMapper = mock(CustomerMapper.class);
        service = new CustomerTagServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "tagMapper", tagMapper);
        CustomerDataScopeTestSupport.inject(service, "tagRelMapper", tagRelMapper);
        CustomerDataScopeTestSupport.inject(service, "customerMapper", customerMapper);
        CustomerDataScopeTestSupport.inject(service, "changeLogService", mock(ICustomerChangeLogService.class));
        CustomerDataScopeTestSupport.login(7L, "salesperson");
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void selectTagsBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectTagsByCustomerId(5L)).getCode());
        verify(tagRelMapper, never()).selectList(any());
    }

    @Test
    void bindTagsBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.bindTags(5L, List.of(1L))).getCode());
        verify(tagRelMapper, never()).delete(any());
        verify(tagRelMapper, never()).insert(any(CustomerTagRel.class));
    }
}
