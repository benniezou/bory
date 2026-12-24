package com.bory.customer.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.customer.mapper.CustomerMapper;
import com.bory.customer.mapper.CustomerTagMapper;
import com.bory.customer.mapper.CustomerTagRelMapper;
import com.bory.customer.support.CustomerBatchGuard;
import com.bory.customer.support.CustomerDataScopeTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * C-16（v35 CUS-006/011）：批量入参必须在触库前被上限拦住，避免超长 IN 列表与随之拉长的级联事务。
 */
class CustomerBatchLimitTest
{
    private CustomerMapper customerMapper;

    private CustomerServiceImpl customerService;

    private CustomerTagServiceImpl tagService;

    @BeforeEach
    void setUp()
    {
        customerMapper = mock(CustomerMapper.class);
        customerService = new CustomerServiceImpl();
        CustomerDataScopeTestSupport.inject(customerService, "customerMapper", customerMapper);

        tagService = new CustomerTagServiceImpl();
        CustomerDataScopeTestSupport.inject(tagService, "customerMapper", customerMapper);
        CustomerDataScopeTestSupport.inject(tagService, "tagMapper", mock(CustomerTagMapper.class));
        CustomerDataScopeTestSupport.inject(tagService, "tagRelMapper", mock(CustomerTagRelMapper.class));

        CustomerDataScopeTestSupport.login(7L, "sales_manager");
    }

    @AfterEach
    void tearDown()
    {
        SecurityContextHolder.clearContext();
    }

    @Test
    void oversizedCustomerIdsRejectedBeforeAnyQuery()
    {
        Long[] ids = ids(CustomerBatchGuard.MAX_BATCH_SIZE + 1);

        ServiceException error = assertThrows(ServiceException.class,
                () -> customerService.deleteCustomerByIds(ids));
        assertEquals(400, error.getCode(), "越界批量应作为入参错误返回 400");
        assertTrue(error.getMessage().contains(String.valueOf(CustomerBatchGuard.MAX_BATCH_SIZE)),
                "提示语应含上限值，实际：" + error.getMessage());
        verify(customerMapper, never()).selectByIds(any());
    }

    @Test
    void oversizedTagListRejectedBeforeAnyQuery()
    {
        assertThrows(ServiceException.class, () -> tagService.bindTags(1L, tagIds(CustomerBatchGuard.MAX_BATCH_SIZE + 1)));
        verify(customerMapper, never()).selectById(any());
    }

    /** 上限值内不得误伤：请求应继续走到后续校验（此处是客户不存在） */
    @Test
    void boundarySizedBatchReachesNextValidation()
    {
        ServiceException error = assertThrows(ServiceException.class,
                () -> tagService.bindTags(1L, tagIds(CustomerBatchGuard.MAX_BATCH_SIZE)));
        assertTrue(error.getMessage().contains("客户不存在"),
                "边界内的批量不应被上限拦住，实际：" + error.getMessage());
    }

    private static Long[] ids(int count)
    {
        Long[] ids = new Long[count];
        for (int i = 0; i < count; i++)
        {
            ids[i] = (long) (i + 1);
        }
        return ids;
    }

    private static List<Long> tagIds(int count)
    {
        List<Long> tagIds = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            tagIds.add((long) (i + 1));
        }
        return tagIds;
    }
}
