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
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.mapper.CustomerContactMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerContactServiceImplDataScopeTest
{
    private CustomerContactMapper contactMapper;

    private CustomerMapper customerMapper;

    private CustomerContactServiceImpl service;

    @BeforeEach
    void setUp()
    {
        contactMapper = mock(CustomerContactMapper.class);
        customerMapper = mock(CustomerMapper.class);
        service = new CustomerContactServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "contactMapper", contactMapper);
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
                () -> service.selectContactListByCustomerId(5L, false)).getCode());

        when(customerMapper.selectById(6L)).thenReturn(CustomerDataScopeTestSupport.customer(6L, null, "0"));
        when(contactMapper.selectList(any())).thenReturn(List.of());
        assertEquals(0, service.selectContactListByCustomerId(6L, false).size());
    }

    @Test
    void detailBlocksOtherOwnedCustomer()
    {
        when(contactMapper.selectById(7L)).thenReturn(contact());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectContactById(7L, false)).getCode());
    }

    @Test
    void insertBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));
        CustomerContact submit = contact();
        submit.setId(null);

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.insertContact(submit)).getCode());
        verify(contactMapper, never()).insert(any(CustomerContact.class));
    }

    @Test
    void updateBlocksOtherOwnedCustomer()
    {
        when(contactMapper.selectById(7L)).thenReturn(contact());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));
        CustomerContact submit = contact();
        submit.setContactName("新姓名");

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.updateContact(submit)).getCode());
        verify(contactMapper, never()).updateById(any(CustomerContact.class));
    }

    @Test
    void deleteBlocksOtherOwnedCustomer()
    {
        when(contactMapper.selectById(7L)).thenReturn(contact());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.deleteContactByIds(new Long[] { 7L })).getCode());
        verify(contactMapper, never()).deleteById(any(Long.class));
    }

    private CustomerContact contact()
    {
        CustomerContact contact = new CustomerContact();
        contact.setId(7L);
        contact.setCustomerId(5L);
        contact.setContactName("联系人");
        contact.setMobile("13812348000");
        return contact;
    }
}
