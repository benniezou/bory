package com.bory.common.utils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * P4-036/P4-037：缓存动作必须能延迟到事务提交后执行；
 * 无活动事务时（单测/非事务调用）退化为立即执行。
 */
class TransactionUtilsTest
{
    @AfterEach
    void tearDown()
    {
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void runsImmediatelyWithoutActiveSynchronization()
    {
        AtomicBoolean ran = new AtomicBoolean(false);

        TransactionUtils.afterCommit(() -> ran.set(true));

        assertTrue(ran.get());
    }

    @Test
    void defersUntilAfterCommitWhenSynchronizationActive()
    {
        TransactionSynchronizationManager.initSynchronization();
        AtomicBoolean ran = new AtomicBoolean(false);

        TransactionUtils.afterCommit(() -> ran.set(true));

        assertFalse(ran.get());
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        assertTrue(ran.get());
    }
}
