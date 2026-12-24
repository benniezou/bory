package com.bory.customer.support;

import java.util.Collection;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;

/**
 * 客户域批量入参上限。
 * <p>
 * 删除为客户主档 + 五张子表的级联逻辑删除，绑定标签为「先删后插」，两者都在同一事务内；
 * 不设上限时一次请求可把任意长的 ID 列表带进 IN 子句并长时间持有行锁。
 * </p>
 */
public final class CustomerBatchGuard
{
    /** 单次批量操作上限（条） */
    public static final int MAX_BATCH_SIZE = 200;

    private CustomerBatchGuard()
    {
    }

    public static void assertWithinLimit(Collection<?> ids)
    {
        if (ids != null && ids.size() > MAX_BATCH_SIZE)
        {
            throw new ServiceException("单次批量操作最多 " + MAX_BATCH_SIZE + " 条，当前 " + ids.size()
                    + " 条", HttpStatus.BAD_REQUEST);
        }
    }

    public static void assertWithinLimit(Object[] ids)
    {
        if (ids != null && ids.length > MAX_BATCH_SIZE)
        {
            throw new ServiceException("单次批量操作最多 " + MAX_BATCH_SIZE + " 条，当前 " + ids.length
                    + " 条", HttpStatus.BAD_REQUEST);
        }
    }
}
