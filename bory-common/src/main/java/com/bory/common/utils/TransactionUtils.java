package com.bory.common.utils;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 事务回调工具。
 *
 * @author bory
 */
public final class TransactionUtils
{
    private TransactionUtils()
    {
    }

    /**
     * 事务提交后执行；无活动事务（含单元测试直接调用）时立即执行。
     *
     * @param action 提交后动作
     */
    public static void afterCommit(Runnable action)
    {
        if (TransactionSynchronizationManager.isSynchronizationActive())
        {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization()
            {
                @Override
                public void afterCommit()
                {
                    action.run();
                }
            });
        }
        else
        {
            action.run();
        }
    }
}
