package com.bory.common.core.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.common.exception.UtilException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 分页排序解析：合法单列正常进入 OrderItem，多列排序在查询前直接拒绝而非截断。
 */
class BaseControllerSortTest
{
    private static class SortController extends BaseController
    {
        <T> Page<T> page()
        {
            return startPage();
        }
    }

    @AfterEach
    void tearDown()
    {
        RequestContextHolder.resetRequestAttributes();
    }

    private static HttpServletRequest request(String orderByColumn, String isAsc)
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getParameter("pageNum")).thenReturn("1");
        when(request.getParameter("pageSize")).thenReturn("10");
        when(request.getParameter("orderByColumn")).thenReturn(orderByColumn);
        when(request.getParameter("isAsc")).thenReturn(isAsc);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        return request;
    }

    @Test
    void singleColumnSortBecomesOrderItem()
    {
        request("createTime", "descending");

        Page<Object> page = new SortController().page();

        assertEquals(1, page.orders().size());
        OrderItem order = page.orders().get(0);
        assertEquals("create_time", order.getColumn());
        assertFalse(order.isAsc());
    }

    @Test
    void multiColumnSortIsRejectedInsteadOfSilentlyTruncated()
    {
        request("createTime, id", "asc");

        assertThrows(UtilException.class, () -> new SortController().page());
    }
}
