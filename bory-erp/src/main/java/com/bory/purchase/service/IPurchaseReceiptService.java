package com.bory.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.purchase.domain.PurchaseReceipt;

import java.util.List;

/**
 * 采购收货 Service 接口
 * <p>
 * 收货确认是唯一会改写订单累计数量与执行状态的入口：落收货单、回写订单行、
 * 刷新订单状态在同一事务内完成；作废按原路扣回，数量不足时拒绝作废。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IPurchaseReceiptService
{
    /**
     * 查询收货单列表（不含明细）
     *
     * @param query 查询条件（单号模糊，订单/单据状态精确）
     * @return 收货单集合
     */
    List<PurchaseReceipt> selectReceiptList(PurchaseReceipt query);

    /**
     * 分页查询收货单列表，条件与 {@link #selectReceiptList(PurchaseReceipt)} 同源
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<PurchaseReceipt> selectReceiptPage(Page<PurchaseReceipt> page, PurchaseReceipt query);

    /**
     * 查询收货单详情（含明细，物料展示字段已回填）
     *
     * @param id 收货单ID
     * @return 收货单详情；不存在时抛出业务异常
     */
    PurchaseReceipt selectReceiptById(Long id);

    /**
     * 收货确认：校验收货数量恒等式与订单剩余量，回写订单行累计数量并刷新订单状态
     *
     * @param receipt 收货单（poId 与 items 必填，供应商与发号由服务端补全）
     * @return 新收货单ID
     */
    Long createReceipt(PurchaseReceipt receipt);

    /**
     * 作废收货单：数量原路扣回，单据状态置为 3；订单已关闭时拒绝作废
     *
     * @param id 收货单ID
     * @return 受影响行数
     */
    int cancelReceipt(Long id);
}
