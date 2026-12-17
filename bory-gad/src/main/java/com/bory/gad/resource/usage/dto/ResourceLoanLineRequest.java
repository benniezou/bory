package com.bory.gad.resource.usage.dto;

import java.math.BigDecimal;

/**
 * 办公资源借用明细请求。
 */
public class ResourceLoanLineRequest {

    private Long resourceId;
    private Long allocationId;
    private BigDecimal loanQty;
    private String conditionBefore;

    public Long getResourceId() {
        return resourceId;
    }

    public void setResourceId(Long resourceId) {
        this.resourceId = resourceId;
    }

    public Long getAllocationId() {
        return allocationId;
    }

    public void setAllocationId(Long allocationId) {
        this.allocationId = allocationId;
    }

    public BigDecimal getLoanQty() {
        return loanQty;
    }

    public void setLoanQty(BigDecimal loanQty) {
        this.loanQty = loanQty;
    }

    public String getConditionBefore() {
        return conditionBefore;
    }

    public void setConditionBefore(String conditionBefore) {
        this.conditionBefore = conditionBefore;
    }
}
