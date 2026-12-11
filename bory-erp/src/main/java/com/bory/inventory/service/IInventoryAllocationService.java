package com.bory.inventory.service;

import java.util.List;

import com.bory.inventory.domain.InventoryBalance;
import com.bory.inventory.domain.InventoryReservation;
import com.bory.inventory.domain.dto.ReserveFifoCommand;
import com.bory.inventory.domain.vo.MaterialHeldQty;
import com.bory.inventory.domain.vo.ReserveFifoResult;

/**
 * 库存分配策略服务：跨模块锁料与预占读数的唯一入口
 * <p>
 * 候选余额的过滤、排序与行锁顺序统一在本服务内固定（(gmt_create, id) 升序、逐行
 * selectByIdForUpdate 后按权威可用量分配），业务模块只描述「哪个来源单据要锁多少」，
 * 不再直接访问 inv_balance / inv_reservation 的 Mapper。写路径仍全部落到
 * IInventoryPostingService，保证「余额只能由流水推导」不被绕过。
 * </p>
 *
 * @author bory
 * @date 2026-12-11
 */
public interface IInventoryAllocationService
{
    /**
     * FIFO 锁料：按物料 + 仓库取可用余额候选，逐行加锁后分配并建立预占。
     *
     * @param command 锁料命令（物料、仓库、需求量、来源单据与操作人）
     * @return 实际锁定数量与生成的预占凭证
     */
    ReserveFifoResult reserveFifo(ReserveFifoCommand command);

    /**
     * 按ID只读余额行（不锁行）。
     */
    InventoryBalance getBalance(Long balanceId);

    /**
     * 按六维（物料/仓库/库区/库位/批次/库存状态）锁定余额行，语义同 BalanceMapper.selectForUpdate；
     * 找不到返回 null。
     */
    InventoryBalance lockBalance(Long materialId, Long warehouseSiteId, Long zoneSiteId, Long locationSiteId,
            String lotNo, String stockStatus);

    /**
     * 按五维（物料/仓库/库位/批次/库存状态）取ID最大的一条余额，找不到返回 null。
     */
    InventoryBalance findLatestBalance(Long materialId, Long warehouseSiteId, Long locationSiteId, String lotNo,
            String stockStatus);

    /**
     * 可用余额候选：stock_status=AVAILABLE 且 available_qty>0，按 (gmt_create, id) 升序。
     */
    List<InventoryBalance> listAvailableBalancesFifo(Long materialId, Long warehouseSiteId);

    /**
     * 来源单据的有效预占（ACTIVE/PARTIAL），按 (gmt_create, id) 升序。
     */
    List<InventoryReservation> listActiveBySourceDoc(String sourceDocType, Long sourceDocId);

    /**
     * 按来源单据集合汇总有效预占量（预占 − 已核销，负数按 0），按物料分组；
     * 单据ID每批 500 查询后合并。
     */
    List<MaterialHeldQty> sumHeldBySourceDocIds(String sourceDocType, List<Long> sourceDocIds);
}
