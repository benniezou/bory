package com.bory.purchase.domain.dto;

import com.bory.purchase.domain.PurchaseOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 采购订单变更申请入参
 * <p>
 * 仅已生效（非草稿/已驳回）且未关闭的订单走本通道：order 为变更后的完整订单内容
 * （订单头 + 明细行，语义同编辑表单），服务端按单计算金额并冻结为 after_data 快照，
 * 审批通过前不改动订单。草稿/已驳回订单仍走原 updateOrder。
 * </p>
 *
 * @author bory
 * @date 2026-12-15
 */
public class PurchaseOrderChangeDTO
{
    /** 采购订单ID */
    @NotNull(message = "采购订单ID不能为空")
    private Long orderId;

    /** 变更类型：QTY/DELIVERY/PRICE/ITEMS/MIXED（字典 erp_purchase_order_change_type） */
    @NotBlank(message = "变更类型不能为空")
    private String changeType;

    /** 变更原因（必填，上限 500 字与列宽一致） */
    @NotBlank(message = "变更原因不能为空")
    @Size(max = 500, message = "变更原因不能超过 500 字")
    private String changeReason;

    /** 变更后订单内容（订单头 + 明细行） */
    @Valid
    @NotNull(message = "变更后订单内容不能为空")
    private PurchaseOrder order;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    public PurchaseOrder getOrder() { return order; }
    public void setOrder(PurchaseOrder order) { this.order = order; }
}
