package com.bory.gad.canteen.meal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD 员工就餐记录（gad_canteen_meal_record）。
 */
@TableName("gad_canteen_meal_record")
public class CanteenMealRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("meal_record_no")
    private String mealRecordNo;

    @TableField("canteen_id")
    private Long canteenId;

    @TableField("service_plan_id")
    private Long servicePlanId;

    @TableField("meal_period_id")
    private Long mealPeriodId;

    @TableField("employee_id")
    private Long employeeId;

    @TableField("employee_name")
    private String employeeName;

    @TableField("department_id")
    private Long departmentId;

    @TableField("diner_type")
    private String dinerType;

    @TableField("meal_method")
    private String mealMethod;

    @TableField("meal_at")
    private LocalDateTime mealAt;

    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("gross_amount")
    private BigDecimal grossAmount;

    @TableField("subsidy_amount")
    private BigDecimal subsidyAmount;

    @TableField("payable_amount")
    private BigDecimal payableAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("payment_method")
    private String paymentMethod;

    @TableField("external_record_no")
    private String externalRecordNo;

    @TableField("record_source")
    private String recordSource;

    @TableField("record_status")
    private String recordStatus;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("recorded_at")
    private LocalDateTime recordedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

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
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
