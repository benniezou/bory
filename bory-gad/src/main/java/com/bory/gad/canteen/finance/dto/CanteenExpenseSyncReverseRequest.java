package com.bory.gad.canteen.finance.dto;

/** 餐厅费用归集冲销请求（仅 SUCCESS/SYNCED → REVERSED，保留 gad10_expense_id/gad10_synced_at 追踪）。 */
public class CanteenExpenseSyncReverseRequest {

    /** 冲销原因（必填） */
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
