package com.bory.gad.canteen.meal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 餐饮补贴标准（gad_canteen_subsidy_rule）。
 */
@TableName("gad_canteen_subsidy_rule")
public class CanteenSubsidyRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("subsidy_code")
    private String subsidyCode;

    @TableField("subsidy_name")
    private String subsidyName;

    @TableField("employee_type")
    private String employeeType;

    @TableField("department_id")
    private Long departmentId;

    @TableField("meal_period_id")
    private Long mealPeriodId;

    @TableField("subsidy_method")
    private String subsidyMethod;

    @TableField("subsidy_amount")
    private BigDecimal subsidyAmount;

    @TableField("subsidy_rate")
    private BigDecimal subsidyRate;

    @TableField("max_subsidy_amount")
    private BigDecimal maxSubsidyAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("effective_from")
    private LocalDate effectiveFrom;

    @TableField("effective_to")
    private LocalDate effectiveTo;

    @TableField("status")
    private String status;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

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
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
