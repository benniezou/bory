package com.bory.dms.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessResourceFailureException;
import com.bory.common.core.domain.AjaxResult;

class FileExceptionAdviceTest
{
    @Test
    void adviceRunsBeforeGlobalExceptionHandler()
    {
        Order order = FileExceptionAdvice.class.getAnnotation(Order.class);
        assertNotNull(order, "FileExceptionAdvice 必须声明 @Order，避免被 GlobalExceptionHandler 抢先兜底");
        assertEquals(Ordered.HIGHEST_PRECEDENCE, order.value());
    }

    @Test
    void dataAccessExceptionKeepsDataProcessErrorMessage()
    {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/common/v1/files/directories");

        AjaxResult result = new FileExceptionAdvice().handleDataAccessException(
                new DataAccessResourceFailureException("table missing"), request);

        assertEquals("数据处理失败，请联系管理员", result.get("msg"));
    }
}
