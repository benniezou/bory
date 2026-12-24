package com.bory.gad.purchase.dto;

/** 月结动作请求（关账/重开共用原因）。 */
public class StockPeriodCloseActionRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
