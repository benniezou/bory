package com.bory.gad.base.supplier.dto;

/** 供应商启停请求。 */
public class SupplierStatusRequest {

    private String targetStatus;

    private String reason;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
