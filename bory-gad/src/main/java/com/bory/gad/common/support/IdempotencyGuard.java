package com.bory.gad.common.support;

import com.bory.common.support.mapper.IdempotencyMapper;

/**
 * 兼容旧包路径的过渡别名，待现有测试迁移至
 * {@link com.bory.common.support.IdempotencyGuard} 后删除。
 *
 * @deprecated 使用 {@link com.bory.common.support.IdempotencyGuard}
 */
@Deprecated
public class IdempotencyGuard extends com.bory.common.support.IdempotencyGuard
{
    public IdempotencyGuard(IdempotencyMapper idempotencyMapper)
    {
        super(idempotencyMapper);
    }
}
