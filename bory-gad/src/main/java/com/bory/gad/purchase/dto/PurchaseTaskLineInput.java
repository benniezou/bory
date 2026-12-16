package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 采购任务明细行输入：只允许传锚点与分派量，物品快照全部服务端从请购明细复制。 */
public class PurchaseTaskLineInput {

    /** 请购明细ID（必填锚点，02.1.4 §3） */
    private Long requestLineId;

    /** 本次分派数量（采购单位，&gt;0，≤ 剩余可分配量） */
    private BigDecimal assignedQty;

    private String remark;

    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public BigDecimal getAssignedQty() { return assignedQty; }
    public void setAssignedQty(BigDecimal assignedQty) { this.assignedQty = assignedQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
