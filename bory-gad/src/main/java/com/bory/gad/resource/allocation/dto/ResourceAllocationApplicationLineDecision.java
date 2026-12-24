package com.bory.gad.resource.allocation.dto;

import java.math.BigDecimal;

/** 办公资源分配申请审核明细决策（按明细调整批准数量）。 */
public class ResourceAllocationApplicationLineDecision {

    private Long lineId;

    /** 批准数量，为空默认取申请数量 */
    private BigDecimal approvedQty;

    public Long getLineId() { return lineId; }
    public void setLineId(Long lineId) { this.lineId = lineId; }
    public BigDecimal getApprovedQty() { return approvedQty; }
    public void setApprovedQty(BigDecimal approvedQty) { this.approvedQty = approvedQty; }
}
