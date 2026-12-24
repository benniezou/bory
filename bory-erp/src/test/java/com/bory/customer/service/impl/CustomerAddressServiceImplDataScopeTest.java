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
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.mapper.CustomerAddressMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerAddressServiceImplDataScopeTest
{
    private CustomerAddressMapper addressMapper;

    private CustomerMapper customerMapper;

    private CustomerAddressServiceImpl service;

    @BeforeEach
    void setUp()
    {
        addressMapper = mock(CustomerAddressMapper.class);
        customerMapper = mock(CustomerMapper.class);
        service = new CustomerAddressServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "addressMapper", addressMapper);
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
    void listBlocksOtherOwnedCustomerButAllowsPublicPool()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));
        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectAddressListByCustomerId(5L, false)).getCode());

        when(customerMapper.selectById(6L)).thenReturn(CustomerDataScopeTestSupport.customer(6L, null, "0"));
        when(addressMapper.selectList(any())).thenReturn(List.of());
        assertEquals(0, service.selectAddressListByCustomerId(6L, false).size());
    }

    @Test
    void detailBlocksOtherOwnedCustomer()
    {
        when(addressMapper.selectById(7L)).thenReturn(address());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectAddressById(7L, false)).getCode());
    }

    @Test
    void insertBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));
        CustomerAddress submit = address();
        submit.setId(null);

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.insertAddress(submit)).getCode());
        verify(addressMapper, never()).insert(any(CustomerAddress.class));
    }

    @Test
    void updateBlocksOtherOwnedCustomer()
    {
        when(addressMapper.selectById(7L)).thenReturn(address());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));
        CustomerAddress submit = address();
        submit.setReceiverName("新收件人");

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.updateAddress(submit)).getCode());
        verify(addressMapper, never()).updateById(any(CustomerAddress.class));
    }

    @Test
    void deleteBlocksOtherOwnedCustomer()
    {
        when(addressMapper.selectById(7L)).thenReturn(address());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.deleteAddressByIds(new Long[] { 7L })).getCode());
        verify(addressMapper, never()).deleteById(any(Long.class));
    }

    private CustomerAddress address()
    {
        CustomerAddress address = new CustomerAddress();
        address.setId(7L);
        address.setCustomerId(5L);
        address.setReceiverName("收件人");
        address.setReceiverMobile("13812348000");
        address.setDetailAddress("某市某区某路1号");
        return address;
    }
}
