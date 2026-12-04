package com.bory.common.utils;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 乐观锁冲突的服务层判定（DEF-005）。
 *
 * <p>只测「什么情况下抛、抛出来的 code 和文案是什么」。真正的拦截效果
 * （两个线程同时 PUT，必须有一方拿到 409）由 erp-test/api/def005_optimistic_lock_smoke.py 覆盖——
 * 那里才能验证拦截器确实注册了、SQL 里确实拼了 {@code AND version = 原值}。</p>
 */
class OptimisticLockUtilsTest
{
    @Test
    @DisplayName("缺少版本号：抛 409，提示刷新页面")
    void missingVersionIsConflict()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> OptimisticLockUtils.requireVersion(null, "采购订单"));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertTrue(e.getMessage().contains("采购订单"), e.getMessage());
        assertTrue(e.getMessage().contains("版本号"), e.getMessage());
    }

    @Test
    @DisplayName("版本号为 0 也是合法提交（首次保存）")
    void zeroVersionIsAllowed()
    {
        assertDoesNotThrow(() -> OptimisticLockUtils.requireVersion(0, "采购订单"));
    }

    @Test
    @DisplayName("版本号为 1 也是合法提交")
    void positiveVersionIsAllowed()
    {
        assertDoesNotThrow(() -> OptimisticLockUtils.requireVersion(1, "采购订单"));
    }

    @Test
    @DisplayName("更新 0 行：抛 409，提示已被他人修改或删除")
    void zeroRowsIsConflict()
    {
        ServiceException e = assertThrows(ServiceException.class,
                () -> OptimisticLockUtils.checkUpdated(0, "供应商"));
        assertEquals(HttpStatus.CONFLICT, e.getCode());
        assertTrue(e.getMessage().contains("供应商"), e.getMessage());
        assertTrue(e.getMessage().contains("刷新"), e.getMessage());
    }

    @Test
    @DisplayName("负数行数同样视为冲突（防御异常驱动）")
    void negativeRowsIsConflict()
    {
        assertThrows(ServiceException.class, () -> OptimisticLockUtils.checkUpdated(-1, "供应商"));
    }

    @Test
    @DisplayName("更新 1 行或更多：不抛")
    void positiveRowsPass()
    {
        assertDoesNotThrow(() -> OptimisticLockUtils.checkUpdated(1, "供应商"));
        assertDoesNotThrow(() -> OptimisticLockUtils.checkUpdated(3, "供应商"));
    }
}
