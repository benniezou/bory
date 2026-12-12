package com.bory.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.vo.PurchaseOrderOptionVO;

import java.util.List;

/**
 * 采购订单 Service 接口
 * <p>
 * 订单是采购链条的中枢：审批通过才允许收货，执行状态（待执行/部分到货/已完成/已关闭）
 * 只由收货单回写，前端不能直接改。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IPurchaseOrderService
{
    /**
     * 查询采购订单列表（不含明细）
     *
     * @param query 查询条件（单号模糊，供应商/审批状态/执行状态精确）
     * @return 订单集合
     */
    List<PurchaseOrder> selectOrderList(PurchaseOrder query);

    /**
     * 分页查询采购订单列表，条件与 {@link #selectOrderList(PurchaseOrder)} 同源
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<PurchaseOrder> selectOrderPage(Page<PurchaseOrder> page, PurchaseOrder query);

    /**
     * 查询订单详情（含明细，物料与供应商展示字段已回填）
     *
     * @param id 订单ID
     * @return 订单详情；不存在时抛出业务异常
     */
    PurchaseOrder selectOrderById(Long id);

    /**
     * 新增订单：服务端发号、按行重算金额并汇总
     *
     * @param order 订单（item 至少一行）
     * @return 新订单ID
     */
    Long createOrder(PurchaseOrder order);

    /**
     * 修改订单：仅草稿/已驳回可改，明细按 ID 增量同步，已收货行不可删除
     *
     * @param order 订单（含 items）
     * @return 受影响行数
     */
    int updateOrder(PurchaseOrder order);

    /**
     * 批量删除订单（逻辑删除）：仅草稿/已驳回且无收货记录
     *
     * @param ids 订单ID数组
     * @return 处理条数
     */
    int deleteOrderByIds(Long[] ids);

    /**
     * 审批生效：audit_status 置为 2，之后才允许收货
     *
     * @param id 订单ID
     * @return 受影响行数
     */
    int approveOrder(Long id);

    /**
     * 关闭订单：执行状态置为 3，关闭后不再允许收货/作废收货单；
     * 仅已生效且执行中（待执行/部分到货）允许，已完成/草稿/已驳回拒绝
     *
     * @param id 订单ID
     * @return 受影响行数
     */
    int closeOrder(Long id);

    /**
     * 收货页选择器：仅「已生效且未关闭」的订单，最多 50 条
     *
     * @param poNo 单号模糊条件，可为空
     * @return 选项集合
     */
    List<PurchaseOrderOptionVO> selectOrderOptions(String poNo);

    /**
     * 按明细重新计算订单执行状态（收货确认/作废后调用）
     *
     * @param poId 订单ID
     */
    void refreshExecutionStatus(Long poId);
}
