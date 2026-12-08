package com.bory.inventory.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveCommand;

/**
 * 库存预占服务
 * <p>
 * 预占/释放委托 IInventoryPostingService 完成余额行 reserved_qty 的加减，
 * 本服务只负责列表查询与命令构造。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IInventoryReservationService
{
    /**
     * 预占分页查询（单号/来源单号/物料/仓库/状态过滤）
     */
    IPage<InventoryReservation> selectReservationPage(Page<InventoryReservation> page, InventoryReservation query);

    /**
     * 建立预占：锁余额行、累加 reserved_qty 并生成预占凭证
     */
    InventoryReservation reserve(ReserveCommand command, String operator);

    /**
     * 释放预占：退还可预占数量并置状态 RELEASED
     */
    void release(Long id, String operator);
}
