package com.bory.gad.canteen.finance.dto;

/** 餐厅日常费用动作请求（确认/作废共用）。 */
public class CanteenExpenseActionRequest {


    private String reason;

    private String changeReason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
