package com.bory.qms.noncon.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** 处置执行完成 */
public class ActionCompleteDTO
{
    @NotNull(message = "执行记录ID必填")
    private Long actionId;

    @NotNull(message = "已处理数量必须大于 0")
    @DecimalMin(value = "0", inclusive = false, message = "已处理数量必须大于 0")
    private BigDecimal handledQty;

    @DecimalMin(value = "0", message = "合格/仍不合格数量不能为负数")
    private BigDecimal goodQty;

    @DecimalMin(value = "0", message = "合格/仍不合格数量不能为负数")
    private BigDecimal badQty;

    private String actionResult;
    private Long verificationOrderId;
    private Boolean needVerify;

    public Long getActionId() { return actionId; }
    public void setActionId(Long v) { this.actionId = v; }
    public BigDecimal getHandledQty() { return handledQty; }
    public void setHandledQty(BigDecimal v) { this.handledQty = v; }
    public BigDecimal getGoodQty() { return goodQty; }
    public void setGoodQty(BigDecimal v) { this.goodQty = v; }
    public BigDecimal getBadQty() { return badQty; }
    public void setBadQty(BigDecimal v) { this.badQty = v; }
    public String getActionResult() { return actionResult; }
    public void setActionResult(String v) { this.actionResult = v; }
    public Long getVerificationOrderId() { return verificationOrderId; }
    public void setVerificationOrderId(Long v) { this.verificationOrderId = v; }
    public Boolean getNeedVerify() { return needVerify; }
    public void setNeedVerify(Boolean v) { this.needVerify = v; }
}
