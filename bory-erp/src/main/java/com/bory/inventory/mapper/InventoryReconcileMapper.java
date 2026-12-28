package com.bory.inventory.mapper;

import java.time.Instant;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.bory.inventory.domain.dto.ReconcileDiffItem;

/**
 * 库存台账对账取数（只读 inv_transaction / inv_balance / gad_site / gad_site_usage，不写库）。
 * 按仓库分片查询，窗口统一为 [startTime, endTime)。
 *
 * @author bory
 */
@Mapper
public interface InventoryReconcileMapper
{
    /** 启用且可选、用途包含 WAREHOUSE 的仓库站点主键，按主键升序 */
    List<Long> listWarehouseIds();

    /** 指定仓库窗口内余额与最新流水不一致，以及流水前后数量不守恒 */
    List<ReconcileDiffItem> findBalanceDiffsByWarehouse(@Param("warehouseId") Long warehouseId,
            @Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    /** 指定仓库窗口内红冲流水与原流水配对异常（孤儿、方向/数量/维度不一致或单据红冲不完整） */
    List<ReconcileDiffItem> findUnbalancedReversalsByWarehouse(@Param("warehouseId") Long warehouseId,
            @Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    /** 指定仓库窗口内重复流水（重复 tx_no、重复幂等键、同签名非反冲重复、同一原流水被重复红冲） */
    List<ReconcileDiffItem> findDuplicateLedgerEntriesByWarehouse(@Param("warehouseId") Long warehouseId,
            @Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    /** 兜底查询：窗口内仓库维度为空、无效（0/-1）或未归属启用仓库的脏流水 */
    List<ReconcileDiffItem> findWarehouseAnomalies(@Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime);
}
