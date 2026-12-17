package com.bory.gad.canteen.meal.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 餐饮补贴标准新增/修改请求（仅 DRAFT 可编辑，编码创建后不可修改）。 */
public class CanteenSubsidyRuleUpsertRequest {

    private Long id;

    private Long companyId;

    private String subsidyCode;

    private String subsidyName;

    private String employeeType;

    private Long departmentId;

    private Long mealPeriodId;

    private String subsidyMethod;

    private BigDecimal subsidyAmount;

    private BigDecimal subsidyRate;

    private BigDecimal maxSubsidyAmount;

    private String currencyCode;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private String status;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSubsidyCode() { return subsidyCode; }
    public void setSubsidyCode(String subsidyCode) { this.subsidyCode = subsidyCode; }
    public String getSubsidyName() { return subsidyName; }
    public void setSubsidyName(String subsidyName) { this.subsidyName = subsidyName; }
    public String getEmployeeType() { return employeeType; }
    public void setEmployeeType(String employeeType) { this.employeeType = employeeType; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public String getSubsidyMethod() { return subsidyMethod; }
    public void setSubsidyMethod(String subsidyMethod) { this.subsidyMethod = subsidyMethod; }
    public BigDecimal getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(BigDecimal subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public BigDecimal getSubsidyRate() { return subsidyRate; }
    public void setSubsidyRate(BigDecimal subsidyRate) { this.subsidyRate = subsidyRate; }
    public BigDecimal getMaxSubsidyAmount() { return maxSubsidyAmount; }
    public void setMaxSubsidyAmount(BigDecimal maxSubsidyAmount) { this.maxSubsidyAmount = maxSubsidyAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
