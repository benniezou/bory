package com.bory.inventory.domain.dto;

import java.math.BigDecimal;

/**
 * 库存台账对账差异明细。
 *
 * @param diffType 差异类型：BALANCE_MISMATCH / REVERSAL_UNBALANCED / DUPLICATE_LEDGER / WAREHOUSE_ANOMALY
 * @param sourceDocType 来源单据类型
 * @param sourceDocId 来源单据主键
 * @param materialId 物料主键
 * @param warehouseId 仓库站点主键；WAREHOUSE_ANOMALY 时保留原始值（可能为空、0 或 -1）
 * @param expectedQty 期望数量
 * @param actualQty 实际数量
 * @param diffQty 差异数量（actualQty - expectedQty）
 * @param detail 差异说明
 */
public record ReconcileDiffItem(
        String diffType,
        String sourceDocType,
        Long sourceDocId,
        Long materialId,
        Long warehouseId,
        BigDecimal expectedQty,
        BigDecimal actualQty,
        BigDecimal diffQty,
        String detail)
{
}
