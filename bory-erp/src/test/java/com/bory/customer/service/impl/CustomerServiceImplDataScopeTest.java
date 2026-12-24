package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.Customer;
import com.bory.customer.domain.CustomerAddress;
import com.bory.customer.domain.CustomerContact;
import com.bory.customer.domain.CustomerExternalRef;
import com.bory.customer.mapper.CustomerAddressMapper;
import com.bory.customer.mapper.CustomerContactMapper;
import com.bory.customer.mapper.CustomerExternalRefMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.service.ICustomerBankService;
import com.bory.customer.service.ICustomerChangeLogService;
import com.bory.customer.service.ICustomerOwnerService;
import com.bory.customer.service.ICustomerTagService;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import com.bory.system.mapper.UserMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.context.SecurityContextHolder;

class CustomerServiceImplDataScopeTest
{
    private CustomerMapper customerMapper;

    private CustomerContactMapper contactMapper;

    private CustomerAddressMapper addressMapper;

    private CustomerExternalRefMapper externalRefMapper;

    private ICustomerBankService bankService;

    private ICustomerOwnerService ownerService;

    private ICustomerTagService tagService;

    private UserMapper sysUserMapper;

    private CustomerServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Customer.class);
        TableInfoHelper.initTableInfo(assistant, CustomerContact.class);
        TableInfoHelper.initTableInfo(assistant, CustomerAddress.class);
        TableInfoHelper.initTableInfo(assistant, CustomerExternalRef.class);
        customerMapper = mock(CustomerMapper.class);
        contactMapper = mock(CustomerContactMapper.class);
        addressMapper = mock(CustomerAddressMapper.class);
        externalRefMapper = mock(CustomerExternalRefMapper.class);
        bankService = mock(ICustomerBankService.class);
        ownerService = mock(ICustomerOwnerService.class);
        tagService = mock(ICustomerTagService.class);
        sysUserMapper = mock(UserMapper.class);
        service = new CustomerServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "customerMapper", customerMapper);
        CustomerDataScopeTestSupport.inject(service, "contactMapper", contactMapper);
        CustomerDataScopeTestSupport.inject(service, "addressMapper", addressMapper);
        CustomerDataScopeTestSupport.inject(service, "externalRefMapper", externalRefMapper);
        CustomerDataScopeTestSupport.inject(service, "bankService", bankService);
        CustomerDataScopeTestSupport.inject(service, "ownerService", ownerService);
        CustomerDataScopeTestSupport.inject(service, "tagService", tagService);
        CustomerDataScopeTestSupport.inject(service, "sysUserMapper", sysUserMapper);
        CustomerDataScopeTestSupport.inject(service, "changeLogService", mock(ICustomerChangeLogService.class));
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void salespersonListAppliesOwnerOrPublicPoolScope()
    {
        CustomerDataScopeTestSupport.login(7L, "salesperson");
        when(customerMapper.selectList(any())).thenReturn(List.of());

        service.selectCustomerList(new Customer());

        LambdaQueryWrapper<Customer> wrapper = captureSelectListWrapper();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("owner_user_id"));
        assertTrue(sql.contains("pool_status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(7L));
        assertTrue(wrapper.getParamNameValuePairs().containsValue("0"));
    }

    @Test
    void salespersonPageAppliesOwnerOrPublicPoolScope()
    {
        CustomerDataScopeTestSupport.login(7L, "salesperson");
        Page<Customer> page = new Page<>(1, 10);
        when(customerMapper.selectCustomerPage(any(), any())).thenReturn(page);

        service.selectCustomerPage(page, new Customer());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Customer>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(customerMapper).selectCustomerPage(any(), captor.capture());
        LambdaQueryWrapper<Customer> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("owner_user_id"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(7L));
    }

    @Test
    void salespersonOptionsApplyOwnerOrPublicPoolScope()
    {
        CustomerDataScopeTestSupport.login(7L, "salesperson");
        when(customerMapper.selectList(any())).thenReturn(List.of());

        service.selectCustomerOptions(new Customer());

        LambdaQueryWrapper<Customer> wrapper = captureSelectListWrapper();
        assertTrue(wrapper.getSqlSegment().contains("owner_user_id"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(7L));
    }

    @Test
    void salespersonCannotViewDetailOfOtherOwnedCustomer()
    {
        CustomerDataScopeTestSupport.login(7L, "salesperson");
        when(customerMapper.selectById(1L))
                .thenReturn(CustomerDataScopeTestSupport.customer(1L, 8L, "1"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.selectCustomerDetailById(1L, false));

        assertEquals(403, ex.getCode());
        verifyNoInteractions(contactMapper, addressMapper, bankService, ownerService, tagService);
    }

    @Test
    void salespersonCanViewPublicPoolDetail()
    {
        CustomerDataScopeTestSupport.login(7L, "salesperson");
        when(customerMapper.selectById(1L))
                .thenReturn(CustomerDataScopeTestSupport.customer(1L, null, "0"));
        when(contactMapper.selectList(any())).thenReturn(List.of());
        when(addressMapper.selectList(any())).thenReturn(List.of());
        when(externalRefMapper.selectList(any())).thenReturn(List.of());
        when(bankService.selectBankListByCustomerId(1L)).thenReturn(List.of());
        when(ownerService.selectOwnerHistory(1L)).thenReturn(List.of());
        when(tagService.selectTagsByCustomerId(1L)).thenReturn(List.of());

        Customer detail = service.selectCustomerDetailById(1L, false);

        assertNotNull(detail);
        assertEquals(1L, detail.getId());
    }

    @Test
    void salespersonCannotUpdateChangeStatusOrDeleteOtherOwnedCustomer()
    {
        CustomerDataScopeTestSupport.login(7L, "salesperson");
        Customer other = CustomerDataScopeTestSupport.customer(1L, 8L, "1");
        when(customerMapper.selectById(1L)).thenReturn(other);
        when(customerMapper.selectByIds(List.of(1L))).thenReturn(List.of(other));

        Customer update = new Customer();
        update.setId(1L);
        update.setShortName("新简称");
        assertEquals(403, assertThrows(ServiceException.class, () -> service.updateCustomer(update)).getCode());

        Customer status = new Customer();
        status.setId(1L);
        status.setStatus("1");
        assertEquals(403, assertThrows(ServiceException.class, () -> service.changeStatus(status)).getCode());

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.deleteCustomerByIds(new Long[] { 1L })).getCode());

        verify(customerMapper, never()).updateById(any(Customer.class));
        verify(customerMapper, never()).deleteByIds(any());
    }

    @Test
    void salesManagerListHasNoOwnerScope()
    {
        CustomerDataScopeTestSupport.login(8L, "sales_manager");
        when(customerMapper.selectList(any())).thenReturn(List.of());

        service.selectCustomerList(new Customer());

        LambdaQueryWrapper<Customer> wrapper = captureSelectListWrapper();
        assertTrue(!wrapper.getSqlSegment().contains("owner_user_id"));
    }

    private LambdaQueryWrapper<Customer> captureSelectListWrapper()
    {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<Customer>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(customerMapper).selectList(captor.capture());
        return captor.getValue();
    }
}
