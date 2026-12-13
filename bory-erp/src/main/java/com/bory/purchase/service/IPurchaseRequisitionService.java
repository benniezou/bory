package com.bory.purchase.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.purchase.domain.PurchaseApprovalRecord;
import com.bory.purchase.domain.PurchaseRequisition;
import com.bory.purchase.domain.dto.BatchDeleteResult;
import com.bory.purchase.domain.dto.PurchaseConvertDTO;

import java.util.List;

/**
 * 采购申请 Service 接口
 * <p>
 * 申请单与订单是「需求 → 执行」的两段：审批通过后按明细剩余可转量生成草稿订单，
 * 转单只推进申请单的 ordered_qty / pr_status，不直接改动订单审批状态。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public interface IPurchaseRequisitionService
{
    /**
     * 查询采购申请列表（不含明细）
     *
     * @param query 查询条件（单号模糊，来源/审批状态/单据状态精确）
     * @return 申请集合
     */
    List<PurchaseRequisition> selectRequisitionList(PurchaseRequisition query);

    /**
     * 分页查询采购申请列表，条件与 {@link #selectRequisitionList(PurchaseRequisition)} 同源
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<PurchaseRequisition> selectRequisitionPage(Page<PurchaseRequisition> page, PurchaseRequisition query);

    /**
     * 查询申请详情（含明细、物料展示字段与剩余可转量）
     *
     * @param id 申请ID
     * @return 申请详情；不存在时抛出业务异常
     */
    PurchaseRequisition selectRequisitionById(Long id);

    /**
     * 新增申请：服务端发号，明细行号按 10 递增，已转数量初始为 0
     *
     * @param requisition 申请（items 至少一行）
     * @return 受影响行数
     */
    int insertRequisition(PurchaseRequisition requisition);

    /**
     * 修改申请：仅草稿/已驳回且未发生转单时可改，明细整体替换
     *
     * @param requisition 申请（含 items）
     * @return 受影响行数
     */
    int updateRequisition(PurchaseRequisition requisition);

    /**
     * 批量删除申请（逻辑删除）：仅草稿/已驳回且未发生转单
     *
     * @param ids 申请ID数组
     * @return 实际删除与被跳过的ID明细
     */
    BatchDeleteResult deleteRequisitionByIds(Long[] ids);

    /**
     * 审批通过：audit_status 置为 2（本模块不接多级审批流，通过即可转单）；
     * 落审批人/时间/意见并写流水
     *
     * @param id       申请ID
     * @param opinion  审批意见，可空（空时服务端补默认文案）
     * @param operator 审批人用户名（控制器取登录名）
     * @return 受影响行数
     */
    int approveRequisition(Long id, String opinion, String operator);

    /**
     * 审批驳回：仅草稿/审批中允许，audit_status 置为 3；意见必填，写流水
     *
     * @param id       申请ID
     * @param opinion  驳回原因，必填
     * @param operator 驳回操作人用户名
     * @return 受影响行数
     */
    int rejectRequisition(Long id, String opinion, String operator);

    /**
     * 撤销审批：已通过的申请在「未发生任何转单」时可撤回到草稿（audit_status 置 0），
     * 清空审批人/时间快照，历史动作仍可在流水表追溯
     *
     * @param id       申请ID
     * @param opinion  撤销原因，可空
     * @param operator 撤销操作人用户名
     * @return 受影响行数
     */
    int withdrawRequisition(Long id, String opinion, String operator);

    /**
     * 关闭申请：pr_status 置为 3（已关闭），关闭后不再允许转单；
     * 仅已审批且未转完（待处理/部分转单）允许，草稿/已驳回请修改或删除
     *
     * @param id       申请ID
     * @param reason   关闭原因，可空
     * @param operator 关闭操作人用户名
     * @return 受影响行数
     */
    int closeRequisition(Long id, String reason, String operator);

    /**
     * 转采购订单：按剩余可转量生成草稿订单，并回写申请明细的已转数量与单据状态
     *
     * @param dto 转单入参（申请ID、供应商、可选的指定行与数量）
     * @return 新订单ID
     */
    Long convertToOrder(PurchaseConvertDTO dto);

    /**
     * 审批留痕流水（倒序）：追溯每次通过/驳回/撤销/关闭的操作人与意见
     *
     * @param prId 申请ID
     * @return 流水集合
     */
    List<PurchaseApprovalRecord> selectApprovalRecords(Long prId);
}
