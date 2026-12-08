package com.bory.inventory.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.inventory.domain.InventoryTransfer;

/**
 * 库存调拨单服务
 * <p>
 * 跨仓调拨与同仓移库共用。过账在同一事务内完成调出 OUT 与调入 IN，
 * 调出余额不足整单回滚。状态机：草稿 DRAFT → 已完成 COMPLETED / 已作废 CANCELLED。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IInventoryTransferService
{
    /**
     * 调拨单分页查询
     */
    IPage<InventoryTransfer> selectTransferPage(Page<InventoryTransfer> page, InventoryTransfer query);

    /**
     * 调拨单详情（含明细行）
     */
    InventoryTransfer selectTransferById(Long id);

    /**
     * 新建草稿调拨单，单号由编码中心 STOCK_TRANSFER 规则发放
     */
    Long createTransfer(InventoryTransfer transfer, String operator);

    /**
     * 修改草稿调拨单：仅 DRAFT 可改，明细整单替换
     */
    void updateTransfer(InventoryTransfer transfer, String operator);

    /**
     * 过账：DRAFT → COMPLETED，同一事务写调出/调入两条流水
     *
     * @return 实际写入的流水条数（每行两条）；已完成重试返回 0
     */
    int postTransfer(Long id, String operator);

    /**
     * 作废：仅草稿可作废
     */
    int cancelTransfer(Long id, String operator);
}
