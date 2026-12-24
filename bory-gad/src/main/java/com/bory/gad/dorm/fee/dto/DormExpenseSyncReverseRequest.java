package com.bory.gad.dorm.fee.dto;

/** 宿舍费用归集冲销请求（仅 SUCCESS/SYNCED → REVERSED，保留 gad10_expense_id 作为追踪）。 */
public class DormExpenseSyncReverseRequest {

    /** 冲销原因（必填） */
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
