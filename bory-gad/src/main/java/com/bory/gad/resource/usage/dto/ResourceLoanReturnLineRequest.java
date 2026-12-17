package com.bory.gad.resource.usage.dto;

import java.math.BigDecimal;

/**
 * 办公资源归还明细行请求。
 */
public class ResourceLoanReturnLineRequest {

    private Long lineId;
    private BigDecimal returnQty;
    private String conditionAfter;

    public Long getLineId() {
        return lineId;
    }

    public void setLineId(Long lineId) {
        this.lineId = lineId;
    }

    public BigDecimal getReturnQty() {
        return returnQty;
    }

    public void setReturnQty(BigDecimal returnQty) {
        this.returnQty = returnQty;
    }

    public String getConditionAfter() {
        return conditionAfter;
    }

    public void setConditionAfter(String conditionAfter) {
        this.conditionAfter = conditionAfter;
    }
}
