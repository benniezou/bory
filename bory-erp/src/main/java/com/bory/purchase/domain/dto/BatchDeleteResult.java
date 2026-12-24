package com.bory.purchase.domain.dto;

import java.util.List;

/**
 * 批量删除结果：实际删除的 ID 与因记录不存在被跳过的 ID。
 * 任一记录业务违规时整批回滚并抛出 ServiceException，不会产生部分删除。
 *
 * @author bory
 * @date 2026-12-13
 */
public class BatchDeleteResult
{
    /** 已实际删除的ID（按请求顺序） */
    private final List<Long> deletedIds;

    /** 因记录不存在而跳过的ID（按请求顺序） */
    private final List<Long> skippedIds;

    public BatchDeleteResult(List<Long> deletedIds, List<Long> skippedIds)
    {
        this.deletedIds = deletedIds;
        this.skippedIds = skippedIds;
    }

    public int getDeletedCount()
    {
        return deletedIds.size();
    }

    public List<Long> getDeletedIds()
    {
        return deletedIds;
    }

    public List<Long> getSkippedIds()
    {
        return skippedIds;
    }
}
