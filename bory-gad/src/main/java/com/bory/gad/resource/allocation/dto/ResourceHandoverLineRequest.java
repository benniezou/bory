package com.bory.gad.resource.allocation.dto;

import java.math.BigDecimal;

/** 办公资源交接明细请求（gad_resource_handover_line）。 */
public class ResourceHandoverLineRequest {

    private Long resourceId;

    private Long allocationId;

    /** 交接数量，为空默认 1，必须大于 0 */
    private BigDecimal handoverQty;

    private String conditionNote;

    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public BigDecimal getHandoverQty() { return handoverQty; }
    public void setHandoverQty(BigDecimal handoverQty) { this.handoverQty = handoverQty; }
    public String getConditionNote() { return conditionNote; }
    public void setConditionNote(String conditionNote) { this.conditionNote = conditionNote; }
}
