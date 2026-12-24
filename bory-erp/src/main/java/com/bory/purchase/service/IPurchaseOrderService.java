package com.bory.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseOrder;
import com.bory.purchase.domain.PurchaseOrderChange;
import com.bory.purchase.domain.dto.BatchDeleteResult;
import com.bory.purchase.domain.dto.PurchaseOrderChangeDTO;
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
     * 提交采购订单变更申请（仅已生效且未关闭订单，草稿/已驳回仍走 updateOrder）：
     * 冻结变更前后订单快照 JSON 与变更原因，审批通过前不改动订单
     *
     * @param dto      变更申请（目标订单内容 + 变更类型 + 变更原因）
     * @param operator 申请人用户名（控制器取登录名）
     * @return 变更单ID
     */
    Long submitOrderChange(PurchaseOrderChangeDTO dto, String operator);

    /**
     * 审批通过变更申请：按 after_data 快照回写订单头与明细（行明细按 ID 增量协调），
     * 变更单置为已生效并落审批人/时间/意见；重复审批幂等，不重复回写
     *
     * @param id       变更单ID
     * @param opinion  审批意见，可空（空时服务端补默认文案）
     * @param operator 审批人用户名
     * @return 订单回写受影响行数
     */
    int approveOrderChange(Long id, String opinion, String operator);

    /**
     * 驳回变更申请：仅审批中允许，意见必填；只更新变更单状态，不改动订单
     *
     * @param id       变更单ID
     * @param opinion  驳回原因，必填
     * @param operator 驳回操作人用户名
     * @return 受影响行数
     */
    int rejectOrderChange(Long id, String opinion, String operator);

    /**
     * 查询某采购订单的变更历史（倒序）
     *
     * @param poId 采购订单ID
     * @return 变更单集合
     */
    List<PurchaseOrderChange> selectOrderChanges(Long poId);

    /**
     * 查询变更单详情
     *
     * @param id 变更单ID
     * @return 变更单；不存在时抛出业务异常
     */
    PurchaseOrderChange selectOrderChangeById(Long id);

    /**
     * 批量删除订单（逻辑删除）：仅草稿/已驳回且无收货记录
     *
     * @param ids 订单ID数组
     * @return 实际删除与被跳过的ID明细
     */
    BatchDeleteResult deleteOrderByIds(Long[] ids);

    /**
     * 审批生效：audit_status 置为 2，之后才允许收货；落审批人/时间/意见并写流水
     *
     * @param id       订单ID
     * @param opinion  审批意见，可空（空时服务端补默认文案）
     * @param operator 审批人用户名（控制器取登录名）
     * @return 受影响行数
     */
    int approveOrder(Long id, String opinion, String operator);

    /**
     * 审批驳回：仅草稿/审批中允许，audit_status 置为 3；意见必填，写流水
     *
     * @param id       订单ID
     * @param opinion  驳回原因，必填
     * @param operator 驳回操作人用户名
     * @return 受影响行数
     */
    int rejectOrder(Long id, String opinion, String operator);

    /**
     * 撤销审批：已生效订单在「未发生任何收货」时可撤回到草稿（audit_status 置 0），
     * 清空审批人/时间快照，历史动作仍可在流水表追溯
     *
     * @param id       订单ID
     * @param opinion  撤销原因，可空
     * @param operator 撤销操作人用户名
     * @return 受影响行数
     */
    int withdrawOrder(Long id, String opinion, String operator);

    /**
     * 关闭订单：执行状态置为 3，关闭后不再允许收货/作废收货单；
     * 仅已生效且执行中（待执行/部分到货）允许，已完成/草稿/已驳回拒绝
     *
     * @param id 订单ID
     * @return 受影响行数
     */
    int closeOrder(Long id);

    /**
     * 审批留痕流水（倒序）：追溯每次通过/驳回/撤销/关闭的操作人与意见
     *
     * @param poId 订单ID
     * @return 流水集合
     */
    List<PurchaseApprovalRecord> selectApprovalRecords(Long poId);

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
