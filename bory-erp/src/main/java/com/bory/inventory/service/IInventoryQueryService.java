package com.bory.inventory.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryLot;
import com.bory.inventory.domain.InventoryTransaction;
import com.bory.inventory.domain.dto.StockQueryRequest;
import com.bory.inventory.domain.vo.DashboardSummaryVO;

import java.util.List;
import java.util.Map;

/**
 * 库存查询服务（工作台 + 库存查询）
 * <p>
 * 全部为只读查询：工作台汇总取 inv_balance 聚合，库存列表直接读冗余名称快照，
 * 详情页展开批次档案与该余额行的流水。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IInventoryQueryService
{
    /**
     * 工作台汇总指标
     */
    DashboardSummaryVO getDashboardSummary();

    /**
     * 工作台待办：未过账入库单
     */
    List<Map<String, Object>> getDashboardTodos();

    /**
     * 库存余额分页（物料/仓库/库区/库位/批次/状态多维过滤）
     */
    IPage<InventoryBalance> pageStockBalance(StockQueryRequest request);

    /**
     * 库存详情：余额 + 批次档案 + 该余额行流水
     */
    Map<String, Object> getStockDetail(Long balanceId);

    /**
     * 某余额行的流水（最近 200 条）
     */
    List<InventoryTransaction> listStockTransactions(Long balanceId);

    /**
     * 批次下拉选项
     */
    List<InventoryLot> listLotOptions(Long materialId, String lotNo);
}
