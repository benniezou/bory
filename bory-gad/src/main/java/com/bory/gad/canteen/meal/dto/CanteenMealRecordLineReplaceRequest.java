package com.bory.gad.canteen.meal.dto;

import java.util.List;

/** 就餐记录菜品明细整体替换请求（替换后明细合计须与就餐记录金额一致）。 */
public class CanteenMealRecordLineReplaceRequest {

    private Long companyId;

    private Long mealRecordId;

    private List<CanteenMealRecordLineRequest> items;

    private String reason;

    private String changeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getMealRecordId() { return mealRecordId; }
    public void setMealRecordId(Long mealRecordId) { this.mealRecordId = mealRecordId; }
    public List<CanteenMealRecordLineRequest> getItems() { return items; }
    public void setItems(List<CanteenMealRecordLineRequest> items) { this.items = items; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
