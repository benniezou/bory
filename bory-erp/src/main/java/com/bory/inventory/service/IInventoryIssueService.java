package com.bory.inventory.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.inventory.domain.InventoryIssue;
import com.bory.inventory.domain.InventoryIssueItem;

import java.util.List;

/**
 * 仓库出库单服务
 * <p>
 * 承接生产领料、销售出库、其他出库、维修备件。保存只落单据与明细，过账时经
 * IInventoryPostingService.postOutbound 扣减余额并写台账。
 * 状态机：草稿 DRAFT → 已过账 POSTED / 已作废 CANCELLED；
 * 已过账不允许作废，需走红冲 REVERSED（红字回补库存并恢复预占），只有草稿可编辑。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IInventoryIssueService
{
    /**
     * 出库单分页查询
     */
    IPage<InventoryIssue> selectIssuePage(Page<InventoryIssue> page, InventoryIssue query);

    /**
     * 出库单详情（含明细行）
     */
    InventoryIssue selectIssueById(Long id);

    /**
     * 新建草稿出库单，单号由编码中心 STOCK_ISSUE 规则发放
     */
    Long createIssue(InventoryIssue issue, String operator);

    /**
     * 修改草稿出库单：仅 DRAFT 可改，明细整单替换
     */
    void updateIssue(InventoryIssue issue, String operator);

    /**
     * 向草稿追加明细行（追加式，不动既有行，也不重排既有行号）。
     * <p>锁内以最新明细为基底追加，供维修备件等来源单据并入草稿：
     * 调用方无需先读整单再整单替换，不会覆盖仓管的并发修改。</p>
     */
    void appendIssueItems(Long issueId, List<InventoryIssueItem> items, String operator);

    /**
     * 过账：DRAFT → POSTED，按行扣减库存并回填记账成本
     *
     * @return 实际写入的流水条数；已过账重试返回 0
     */
    int postIssue(Long id, String operator);

    /**
     * 作废：仅草稿可作废
     */
    int cancelIssue(Long id, String operator);

    /**
     * 红冲已过账出库单：按原出库流水写红字 IN、回补已核销预占，单据置 REVERSED。
     * <p>
     * 置状态后同事务回调 {@code com.bory.inventory.spi.InventoryIssueReverseHandler}，
     * 由来源域回写自己的单据台账（如生产领料回退工单用料已领量，BORY-12-0178）；
     * 已 REVERSED 的重放短路返回 0 且不回调，台账不会被二次扣减。
     *
     * @return 实际写入的红字流水条数；已红冲重试返回 0
     */
    int reverseIssue(Long id, String operator);

    /**
     * 库存侧红冲入口（/inv/issue/{id}/reverse）：来源单据自有红冲编排的类型拒绝，
     * 其余委托 {@link #reverseIssue(Long, String)}。
     * <p>销售出库单被 reverseIssue 直接红冲只会回补库存与预占，
     * sales_delivery 状态与 sales_order_line 已发量不会随之回退，故必须走发货单红冲流程。</p>
     *
     * @return 实际写入的红字流水条数；已红冲重试返回 0
     */
    int reverseIssueFromInventory(Long id, String operator);

    /**
     * 按来源单据查最新一张草稿出库单（维修备件草稿复用）
     *
     * @param issueType     出库类型（如 REPAIR_PART）
     * @param sourceDocType 来源单据类型（如 ASSET_REPAIR）
     * @param sourceDocId   来源单据ID
     * @return 草稿单（含明细）；没有则返回 null
     */
    InventoryIssue selectDraftBySourceDoc(String issueType, String sourceDocType, Long sourceDocId);
}
