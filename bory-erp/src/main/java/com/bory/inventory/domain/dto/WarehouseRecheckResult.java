package com.bory.inventory.domain.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 单仓重算结果：沿用审计记录窗口重新查询该仓三类差异。
 *
 * @param reconcileDate 对账日期
 * @param warehouseId 仓库站点主键
 * @param windowStart 对账窗口起点（含）
 * @param windowEnd 对账窗口终点（不含）
 * @param itemCount 差异条数
 * @param matched 该仓是否无差异
 * @param items 差异明细
 */
public record WarehouseRecheckResult(
        LocalDate reconcileDate,
        Long warehouseId,
        Instant windowStart,
        Instant windowEnd,
        int itemCount,
        boolean matched,
        List<ReconcileDiffItem> items)
{
    public WarehouseRecheckResult
    {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
