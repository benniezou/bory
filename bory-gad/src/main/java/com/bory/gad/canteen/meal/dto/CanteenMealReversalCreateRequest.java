package com.bory.gad.canteen.meal.dto;

import java.math.BigDecimal;

/**
 * 就餐消费冲销新增请求。
 *
 * <p>冲销金额以就餐记录原始金额（gross_amount）为上限；confirmedBy 必填且不得为申请操作人或原就餐记录制单人。
 */
public class CanteenMealReversalCreateRequest {

    private Long companyId;

    private Long mealRecordId;

    private BigDecimal reversalAmount;

    private String currencyCode;

    private String reversalReason;

    private String reversalStatus;

    private Long confirmedBy;

    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMealRecordId() { return mealRecordId; }
    public void setMealRecordId(Long mealRecordId) { this.mealRecordId = mealRecordId; }
    public BigDecimal getReversalAmount() { return reversalAmount; }
    public void setReversalAmount(BigDecimal reversalAmount) { this.reversalAmount = reversalAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public String getReversalStatus() { return reversalStatus; }
    public void setReversalStatus(String reversalStatus) { this.reversalStatus = reversalStatus; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
