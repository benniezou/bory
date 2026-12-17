package com.bory.gad.vehicle.safety.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆违章记录实体（gad_vehicle_violation）。
 *
 * <p>状态机：UNPROCESSED → PROCESSING → COMPLETED；UNPROCESSED/PROCESSING → DISPUTED；
 * UNPROCESSED/PROCESSING/DISPUTED 可取消（CANCELLED）；COMPLETED/CANCELLED 终态。
 */
@TableName("gad_vehicle_violation")
public class VehicleViolation implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("violation_no")
    private String violationNo;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("driver_id")
    private Long driverId;

    @TableField("trip_id")
    private Long tripId;

    @TableField("violation_at")
    private LocalDateTime violationAt;

    @TableField("violation_location")
    private String violationLocation;

    @TableField("violation_type")
    private String violationType;

    @TableField("violation_description")
    private String violationDescription;

    @TableField("penalty_amount")
    private BigDecimal penaltyAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("penalty_points")
    private Integer penaltyPoints;

    @TableField("responsibility_type")
    private String responsibilityType;

    @TableField("handling_status")
    private String handlingStatus;

    @TableField("handled_by")
    private Long handledBy;

    @TableField("handled_at")
    private LocalDateTime handledAt;

    @TableField("expense_id")
    private Long expenseId;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getViolationNo() { return violationNo; }
    public void setViolationNo(String violationNo) { this.violationNo = violationNo; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public LocalDateTime getViolationAt() { return violationAt; }
    public void setViolationAt(LocalDateTime violationAt) { this.violationAt = violationAt; }
    public String getViolationLocation() { return violationLocation; }
    public void setViolationLocation(String violationLocation) { this.violationLocation = violationLocation; }
    public String getViolationType() { return violationType; }
    public void setViolationType(String violationType) { this.violationType = violationType; }
    public String getViolationDescription() { return violationDescription; }
    public void setViolationDescription(String violationDescription) { this.violationDescription = violationDescription; }
    public BigDecimal getPenaltyAmount() { return penaltyAmount; }
    public void setPenaltyAmount(BigDecimal penaltyAmount) { this.penaltyAmount = penaltyAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getPenaltyPoints() { return penaltyPoints; }
    public void setPenaltyPoints(Integer penaltyPoints) { this.penaltyPoints = penaltyPoints; }
    public String getResponsibilityType() { return responsibilityType; }
    public void setResponsibilityType(String responsibilityType) { this.responsibilityType = responsibilityType; }
    public String getHandlingStatus() { return handlingStatus; }
    public void setHandlingStatus(String handlingStatus) { this.handlingStatus = handlingStatus; }
    public Long getHandledBy() { return handledBy; }
    public void setHandledBy(Long handledBy) { this.handledBy = handledBy; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
