package com.bory.inventory.domain.dto;

import java.time.Instant;
import java.util.List;

/**
 * 库存台账对账报告。
 *
 * @param batchId 批次号，格式 REC-{UUID前8位}
 * @param windowStart 对账窗口起点（含）
 * @param windowEnd 对账窗口终点（不含）
 * @param executedAt 执行时间
 * @param totalWarehouses 本轮纳入对账的仓库总数
 * @param succeededWarehouses 本轮成功完成查询的仓库数
 * @param totalDiffCount 差异明细总数
 * @param completedWithoutErrors 是否所有仓库及兜底查询均执行成功
 * @param matched 是否账实相符（无任何错误且无差异明细）
 * @param items 差异明细不可变列表
 * @param errors 失败仓库明细不可变列表
 */
public record ReconcileReport(
        String batchId,
        Instant windowStart,
        Instant windowEnd,
        Instant executedAt,
        int totalWarehouses,
        int succeededWarehouses,
        int totalDiffCount,
        boolean completedWithoutErrors,
        boolean matched,
        List<ReconcileDiffItem> items,
        List<WarehouseReconcileError> errors)
{
    public ReconcileReport
    {
        items = items == null ? List.of() : List.copyOf(items);
        errors = errors == null ? List.of() : List.copyOf(errors);
    }
}
