package com.bory.gad.canteen.base.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 供餐计划新增/修改请求（计划编号由编号规则 GAD_CANTEEN_SERVICE_PLAN 发号）。 */
public class CanteenServicePlanUpsertRequest {

    private Long id;

    private Long companyId;

    private Long canteenId;

    private String planName;

    private LocalDate serviceDate;

    private Long mealPeriodId;

    private Long menuId;

    private Integer expectedPeople;

    private BigDecimal plannedPortions;

    private BigDecimal actualPortions;

    private String serviceStatus;

    private String remark;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public LocalDate getServiceDate() { return serviceDate; }
    public void setServiceDate(LocalDate serviceDate) { this.serviceDate = serviceDate; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public Long getMenuId() { return menuId; }
    public void setMenuId(Long menuId) { this.menuId = menuId; }
    public Integer getExpectedPeople() { return expectedPeople; }
    public void setExpectedPeople(Integer expectedPeople) { this.expectedPeople = expectedPeople; }
    public BigDecimal getPlannedPortions() { return plannedPortions; }
    public void setPlannedPortions(BigDecimal plannedPortions) { this.plannedPortions = plannedPortions; }
    public BigDecimal getActualPortions() { return actualPortions; }
    public void setActualPortions(BigDecimal actualPortions) { this.actualPortions = actualPortions; }
    public String getServiceStatus() { return serviceStatus; }
    public void setServiceStatus(String serviceStatus) { this.serviceStatus = serviceStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
