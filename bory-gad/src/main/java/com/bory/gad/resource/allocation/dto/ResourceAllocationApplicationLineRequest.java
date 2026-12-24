package com.bory.gad.resource.allocation.dto;

import java.math.BigDecimal;

/** 办公资源分配申请明细请求（gad_resource_allocation_application_line）。 */
public class ResourceAllocationApplicationLineRequest {

    private Long resourceId;

    /** 申请数量，为空默认 1，必须大于 0 */
    private BigDecimal requestedQty;

    private String remark;

    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = requestedQty; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
