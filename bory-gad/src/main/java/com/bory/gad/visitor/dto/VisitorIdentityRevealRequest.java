package com.bory.gad.visitor.dto;

/** 敏感明文查看入参（证件号明文 / 手机号明文共用）。 */
public class VisitorIdentityRevealRequest {


    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
