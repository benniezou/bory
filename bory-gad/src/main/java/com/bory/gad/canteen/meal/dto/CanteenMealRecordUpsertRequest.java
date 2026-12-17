package com.bory.gad.canteen.meal.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 员工就餐记录新增/修改请求。
 *
 * <p>mealRecordNo 仅用于拒绝手工填号（编号由 BusinessNumberGenerator 生成）；
 * 修改仅允许就餐方式、支付方式、备注等非金额字段，消费核心字段不可变。
 */
public class CanteenMealRecordUpsertRequest {

    private Long id;

    private Long companyId;

    private String mealRecordNo;

    private Long canteenId;

    private Long servicePlanId;

    private Long mealPeriodId;

    private Long employeeId;

    private String employeeName;

    private Long departmentId;

    private String dinerType;

    private String mealMethod;

    private LocalDateTime mealAt;

    private BigDecimal quantity;

    private BigDecimal grossAmount;

    private BigDecimal subsidyAmount;

    private BigDecimal payableAmount;

    private String currencyCode;

    private String paymentMethod;

    private String externalRecordNo;

    private String recordSource;

    private String recordStatus;

    private String remark;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getMealRecordNo() { return mealRecordNo; }
    public void setMealRecordNo(String mealRecordNo) { this.mealRecordNo = mealRecordNo; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public Long getServicePlanId() { return servicePlanId; }
    public void setServicePlanId(Long servicePlanId) { this.servicePlanId = servicePlanId; }
    public Long getMealPeriodId() { return mealPeriodId; }
    public void setMealPeriodId(Long mealPeriodId) { this.mealPeriodId = mealPeriodId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDinerType() { return dinerType; }
    public void setDinerType(String dinerType) { this.dinerType = dinerType; }
    public String getMealMethod() { return mealMethod; }
    public void setMealMethod(String mealMethod) { this.mealMethod = mealMethod; }
    public LocalDateTime getMealAt() { return mealAt; }
    public void setMealAt(LocalDateTime mealAt) { this.mealAt = mealAt; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public BigDecimal getSubsidyAmount() { return subsidyAmount; }
    public void setSubsidyAmount(BigDecimal subsidyAmount) { this.subsidyAmount = subsidyAmount; }
    public BigDecimal getPayableAmount() { return payableAmount; }
    public void setPayableAmount(BigDecimal payableAmount) { this.payableAmount = payableAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getExternalRecordNo() { return externalRecordNo; }
    public void setExternalRecordNo(String externalRecordNo) { this.externalRecordNo = externalRecordNo; }
    public String getRecordSource() { return recordSource; }
    public void setRecordSource(String recordSource) { this.recordSource = recordSource; }
    public String getRecordStatus() { return recordStatus; }
    public void setRecordStatus(String recordStatus) { this.recordStatus = recordStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
