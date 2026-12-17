package com.bory.gad.affair.seal.dto;

/** 印章状态变更请求。 */
public class SealStatusRequest {

    /** DRAFT/ACTIVE/SUSPENDED/LOST/DESTROYED/CLOSED */
    private String targetStatus;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
}
