package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.CustomerBank;
import com.bory.customer.mapper.CustomerBankMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerBankServiceImplDataScopeTest
{
    private CustomerBankMapper bankMapper;

    private CustomerMapper customerMapper;

    private CustomerBankServiceImpl service;

    @BeforeEach
    void setUp()
    {
        bankMapper = mock(CustomerBankMapper.class);
        customerMapper = mock(CustomerMapper.class);
        service = new CustomerBankServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "bankMapper", bankMapper);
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
    void listBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectBankListByCustomerId(5L)).getCode());
    }

    @Test
    void detailBlocksOtherOwnedCustomer()
    {
        when(bankMapper.selectById(7L)).thenReturn(bank());
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectBankById(7L)).getCode());
    }

    @Test
    void insertUpdateDeleteAndSetDefaultBlockOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));
        when(bankMapper.selectById(7L)).thenReturn(bank());

        CustomerBank insert = bank();
        insert.setId(null);
        assertEquals(403, assertThrows(ServiceException.class, () -> service.saveBank(insert)).getCode());

        CustomerBank update = bank();
        update.setAccountName("新开户名");
        assertEquals(403, assertThrows(ServiceException.class, () -> service.saveBank(update)).getCode());

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.deleteBankByIds(new Long[] { 7L })).getCode());
        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.setDefaultBank(7L)).getCode());

        verify(bankMapper, never()).insert(any(CustomerBank.class));
        verify(bankMapper, never()).updateById(any(CustomerBank.class));
        verify(bankMapper, never()).deleteById(any(Long.class));
    }

    private CustomerBank bank()
    {
        CustomerBank bank = new CustomerBank();
        bank.setId(7L);
        bank.setCustomerId(5L);
        bank.setAccountName("开户名");
        bank.setBankName("开户行");
        return bank;
    }
}
