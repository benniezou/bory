package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.bory.common.exception.ServiceException;
import com.bory.customer.domain.CustomerChangeLog;
import com.bory.customer.mapper.CustomerChangeLogMapper;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;

class CustomerChangeLogServiceImplDataScopeTest
{
    private CustomerChangeLogMapper changeLogMapper;

    private CustomerMapper customerMapper;

    private CustomerChangeLogServiceImpl service;

    @BeforeEach
    void setUp()
    {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, CustomerChangeLog.class);
        changeLogMapper = mock(CustomerChangeLogMapper.class);
        customerMapper = mock(CustomerMapper.class);
        service = new CustomerChangeLogServiceImpl();
        CustomerDataScopeTestSupport.inject(service, "baseMapper", changeLogMapper);
        CustomerDataScopeTestSupport.inject(service, "objectMapper", new ObjectMapper());
        CustomerDataScopeTestSupport.inject(service, "customerMapper", customerMapper);
        CustomerDataScopeTestSupport.login(7L, "salesperson");
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void selectLogsBlocksOtherOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 8L, "1"));

        assertEquals(403, assertThrows(ServiceException.class,
                () -> service.selectLogs(5L, null)).getCode());
        verify(changeLogMapper, never()).selectList(any());
    }

    @Test
    void selectLogsAllowsOwnedCustomer()
    {
        when(customerMapper.selectById(5L)).thenReturn(CustomerDataScopeTestSupport.customer(5L, 7L, "1"));
        when(changeLogMapper.selectList(any())).thenReturn(List.of());

        assertEquals(List.of(), service.selectLogs(5L, null));
    }
}
