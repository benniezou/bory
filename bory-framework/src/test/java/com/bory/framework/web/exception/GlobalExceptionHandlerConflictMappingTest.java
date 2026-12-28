package com.bory.framework.web.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DeadlockLoserDataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.mock.web.MockHttpServletRequest;

import com.bory.common.constant.HttpStatus;
import com.bory.common.core.domain.AjaxResult;

/**
 * 数据库行锁冲突（锁等待超时、死锁）映射为前端可识别的业务冲突码 409，而非通用数据异常 500。
 */
class GlobalExceptionHandlerConflictMappingTest
{
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void pessimisticLockFailureMapsToConflict()
    {
        assertConflict(new PessimisticLockingFailureException("lock conflict"), "/sales/delivery/1/reverse");
    }

    @Test
    void lockWaitTimeoutMapsToConflict()
    {
        assertConflict(new CannotAcquireLockException("Lock wait timeout exceeded; try restarting transaction"),
                "/sales/delivery/1/reverse");
    }

    @Test
    void deadlockLoserMapsToConflict()
    {
        assertConflict(new DeadlockLoserDataAccessException("Deadlock found when trying to get lock", null),
                "/sales/delivery/1/reverse");
    }

    private void assertConflict(PessimisticLockingFailureException e, String uri)
    {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);

        AjaxResult result = handler.handlePessimisticLockingFailureException(e, request);

        assertEquals(HttpStatus.CONFLICT, result.get(AjaxResult.CODE_TAG));
        assertEquals("数据正在被其他操作处理，请稍后刷新重试", result.get(AjaxResult.MSG_TAG));
        assertEquals(GlobalExceptionHandler.BIZ_CONFLICT, result.get(AjaxResult.BIZ_CODE_TAG));
    }
}
