package com.bory.inventory.domain.dto;

/**
 * 单仓对账失败信息。
 *
 * @param warehouseId 仓库ID
 * @param errorMessage 失败原因摘要
 */
public record WarehouseReconcileError(Long warehouseId, String errorMessage)
{
}
