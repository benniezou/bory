package com.bory.framework.web.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.mock.web.MockHttpServletRequest;

import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;

/**
 * 唯一键冲突与乐观锁版本抢占失败映射为 409 + STATE_INVALID；
 * 其余数据访问异常仍保持通用 500 提示，避免把服务端故障伪装成业务冲突。
 */
class GlobalExceptionHandlerStateInvalidMappingTest
{
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void duplicateKeyMapsToStateInvalid()
    {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/inv/stock/reverse");

        AjaxResult result = handler.handleDuplicateKeyException(
                new DuplicateKeyException("Duplicate entry 'REVERSE:TX-1' for key 'idempotent_key'"), request);

        assertEquals(HttpStatus.CONFLICT, result.get(AjaxResult.CODE_TAG));
        assertEquals("数据已存在或状态已变化，请刷新后重试", result.get(AjaxResult.MSG_TAG));
        assertEquals(GlobalExceptionHandler.STATE_INVALID, result.get(AjaxResult.BIZ_CODE_TAG));
    }

    @Test
    void optimisticLockFailureMapsToStateInvalid()
    {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/inv/stock/reverse");

        AjaxResult result = handler.handleOptimisticLockingFailureException(
                new OptimisticLockingFailureException("version mismatch"), request);

        assertEquals(HttpStatus.CONFLICT, result.get(AjaxResult.CODE_TAG));
        assertEquals("数据已被其他操作修改，请刷新后重试", result.get(AjaxResult.MSG_TAG));
        assertEquals(GlobalExceptionHandler.STATE_INVALID, result.get(AjaxResult.BIZ_CODE_TAG));
    }

    @Test
    void genericDataAccessFailureStillMapsToServerError()
    {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/inv/stock/reverse");

        AjaxResult result = handler.handleDataAccessException(
                new DataAccessResourceFailureException("connection lost"), request);

        assertEquals(HttpStatus.ERROR, result.get(AjaxResult.CODE_TAG));
        assertEquals("数据处理失败，请联系管理员", result.get(AjaxResult.MSG_TAG));
    }
}
