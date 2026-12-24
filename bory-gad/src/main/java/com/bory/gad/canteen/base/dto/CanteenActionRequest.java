package com.bory.gad.canteen.base.dto;

import java.math.BigDecimal;

/** 业务动作请求（发布/失效/取消/确认/开始/完成共用；actualPortions 仅完成供餐计划时有效）。 */
public class CanteenActionRequest {

    private BigDecimal actualPortions;

    private String reason;

    private String changeReason;

    public BigDecimal getActualPortions() { return actualPortions; }
    public void setActualPortions(BigDecimal actualPortions) { this.actualPortions = actualPortions; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
