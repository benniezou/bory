package com.bory.inventory.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.inventory.domain.InventoryCount;

/**
 * 库存盘点单服务
 * <p>
 * 创建时按「仓库/库区」范围快照账面余额生成明细（book_qty 为快照，diff_qty 由数据库生成列计算）；
 * 实盘录入后过账，按行差异写盘盈 COUNT_GAIN / 盘亏 COUNT_LOSS 流水。
 * 状态机：草稿 DRAFT → 已过账 POSTED / 已作废 CANCELLED。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IInventoryCountService
{
    /**
     * 盘点单分页查询
     */
    IPage<InventoryCount> selectCountPage(Page<InventoryCount> page, InventoryCount query);

    /**
     * 盘点单详情（含明细行）
     */
    InventoryCount selectCountById(Long id);

    /**
     * 新建草稿盘点单：按范围快照 inv_balance 生成明细
     */
    Long createCount(InventoryCount count, String operator);

    /**
     * 录入实盘数量（仅 DRAFT 可改）：按明细ID更新 actual_qty 与盘点人
     */
    void updateCount(InventoryCount count, String operator);

    /**
     * 过账：DRAFT → POSTED，按差异写盘盈/盘亏流水
     *
     * @return 实际写入的流水条数；已过账重试返回 0
     */
    int postCount(Long id, String operator);

    /**
     * 作废：仅草稿可作废
     */
    int cancelCount(Long id, String operator);
}
