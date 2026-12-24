package com.bory.inventory.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.inventory.domain.StockReceipt;
import com.bory.inventory.domain.dto.ReceiptPostRequest;
import com.bory.inventory.domain.vo.ReceiptValidationResultVO;

/**
 * 仓库入库单服务
 * <p>
 * 只承接生产入库、退料入库、其他入库三类；采购入库由 bory-purchase 的采购收货单
 * 直接调用台账过账服务，不在本服务产生单据。
 * 状态机：草稿 DRAFT → 待审核 PENDING_AUDIT → 已审核 AUDITED → 已过账 POSTED；
 * 只有草稿可编辑，只有已审核可过账，已过账不可作废（需走冲销）。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
public interface IStockReceiptService
{
    /**
     * 入库单分页查询
     */
    IPage<StockReceipt> selectReceiptPage(Page<StockReceipt> page, StockReceipt query);

    /**
     * 入库单详情（含明细行）
     */
    StockReceipt selectReceiptById(Long id);

    /**
     * 新建草稿入库单，单号由编码中心 STOCK_RECEIPT 规则发放
     *
     * @return 新单据ID
     */
    Long createReceipt(StockReceipt receipt, String operator);

    /**
     * 修改草稿入库单：仅 DRAFT 可改，明细整单替换
     */
    void updateReceipt(StockReceipt receipt, String operator);

    /**
     * 校验单据（保存前提示与提交/过账前拦截共用同一套规则）
     */
    ReceiptValidationResultVO validateReceipt(StockReceipt receipt);

    /**
     * 提交审核：DRAFT → PENDING_AUDIT
     */
    void submitReceipt(Long id, String operator);

    /**
     * 审核通过：PENDING_AUDIT → AUDITED
     */
    void auditReceipt(Long id, String operator);

    /**
     * 过账：AUDITED → POSTED，并写入批次/余额/流水
     *
     * @return 实际写入的流水条数；幂等重放返回 0
     */
    int postReceipt(Long id, ReceiptPostRequest postRequest, String operator);

    /**
     * 作废：非已过账单据可作废；已过账需走红冲
     */
    int cancelReceipt(Long id, String operator);

    /**
     * 红冲：POSTED → REVERSED。按 (STOCK_RECEIPT, id) 定位原始入库流水写红字 OUT 回退库存，
     * 仅已过账单据可红冲；已红冲幂等返回 0。
     *
     * @return 实际写入的红字流水条数
     */
    int reverseReceipt(Long id, String operator);
}
