package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Date;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.bory.common.utils.security.BankAccountCipher;
import com.bory.customer.domain.CustomerBank;
import com.bory.customer.mapper.CustomerBankMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerBankServiceImplUniqueConstraintTest
{
    private static final String HASH = "4814965dfcef074b1b2d57de5ce26bb5972d88c1edd92707e051ab2ef2f02cef";

    private CustomerBankMapper bankMapper;

    private CustomerMapper customerMapper;

    private CustomerBankServiceImpl service;

    @BeforeEach
    void setUp()
    {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                CustomerBank.class);
        bankMapper = mock(CustomerBankMapper.class);
        customerMapper = mock(CustomerMapper.class);
        BankAccountCipher cipher = mock(BankAccountCipher.class);
        when(cipher.encrypt(any())).thenReturn(new byte[] { 1, 2, 3 });
        when(cipher.hash(any())).thenReturn(HASH);
        when(cipher.last4(any())).thenReturn("1234");
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 7L, "1"));
        when(bankMapper.selectCount(any())).thenReturn(0L);
        service = new CustomerBankServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "bankMapper", bankMapper);
        CustomerDataScopeTestSupport.inject(service, "customerMapper", customerMapper);
        CustomerDataScopeTestSupport.inject(service, "bankAccountCipher", cipher);
        CustomerDataScopeTestSupport.inject(service, "changeLogService", mock(ICustomerChangeLogService.class));
        CustomerDataScopeTestSupport.login(7L, "salesperson");
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void insertMapsActiveHashUniqueConflictToDuplicateAccountMessage()
    {
        when(bankMapper.insert(any(CustomerBank.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry '5-" + HASH + "' for key 'customer_bank.uk_bank_active_hash'"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.saveBank(newBank(null, "6222021234567890123", "0")));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("该银行账号已存在，请勿重复录入", e.getMessage());
    }

    @Test
    void insertMapsDefaultAccountUniqueConflictToDefaultAccountMessage()
    {
        when(bankMapper.insert(any(CustomerBank.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry '5' for key 'customer_bank.uk_bank_default'"));

        ServiceException e = assertThrows(ServiceException.class,
                () -> service.saveBank(newBank(null, "6222021234567890123", "1")));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("该客户已存在默认银行账户，请刷新后重试", e.getMessage());
    }

    @Test
    void updateMapsActiveHashUniqueConflictToDuplicateAccountMessage()
    {
        CustomerBank existing = newBank(7L, "6222021234567890123", "0");
        existing.setCustomerId(5L);
        when(bankMapper.selectById(7L)).thenReturn(existing);
        when(bankMapper.updateById(any(CustomerBank.class))).thenThrow(new DuplicateKeyException(
                "Duplicate entry '5-" + HASH + "' for key 'customer_bank.uk_bank_active_hash'"));
        CustomerBank update = newBank(7L, "6222021234567890999", "0");
        update.setCustomerId(5L);

        ServiceException e = assertThrows(ServiceException.class, () -> service.saveBank(update));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertEquals("该银行账号已存在，请勿重复录入", e.getMessage());
    }

    private static CustomerBank newBank(Long id, String accountNo, String isDefault)
    {
        CustomerBank bank = new CustomerBank();
        bank.setId(id);
        bank.setCustomerId(5L);
        bank.setAccountName("开户名");
        bank.setBankName("开户行");
        bank.setBankAccountNo(accountNo);
        bank.setIsDefault(isDefault);
        bank.setStatus("0");
        bank.setCurrency("CNY");
        bank.setGmtCreate(new Date());
        return bank;
    }
}
