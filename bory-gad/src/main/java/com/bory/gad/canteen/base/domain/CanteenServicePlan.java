package com.bory.gad.canteen.base.domain;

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
 * GAD 餐厅供餐计划（gad_canteen_service_plan）。
 */
@TableName("gad_canteen_service_plan")
public class CanteenServicePlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("canteen_id")
    private Long canteenId;

    @TableField("plan_no")
    private String planNo;

    @TableField("plan_name")
    private String planName;

    @TableField("service_date")
    private LocalDate serviceDate;

    @TableField("meal_period_id")
    private Long mealPeriodId;

    @TableField("menu_id")
    private Long menuId;

    @TableField("expected_people")
    private Integer expectedPeople;

    @TableField("planned_portions")
    private BigDecimal plannedPortions;

    @TableField("actual_portions")
    private BigDecimal actualPortions;

    @TableField("service_status")
    private String serviceStatus;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("remark")
    private String remark;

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
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public String getPlanNo() { return planNo; }
    public void setPlanNo(String planNo) { this.planNo = planNo; }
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
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
