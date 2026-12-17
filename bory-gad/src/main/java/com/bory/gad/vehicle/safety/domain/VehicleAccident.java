package com.bory.gad.vehicle.safety.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆事故记录实体（gad_vehicle_accident）。
 *
 * <p>状态机：REPORTED → INVESTIGATING → PROCESSING → RESOLVED → CLOSED；CLOSED 终态不可修改。
 */
@TableName("gad_vehicle_accident")
public class VehicleAccident implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("accident_no")
    private String accidentNo;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("driver_id")
    private Long driverId;

    @TableField("trip_id")
    private Long tripId;

    @TableField("accident_at")
    private LocalDateTime accidentAt;

    @TableField("accident_location")
    private String accidentLocation;

    @TableField("accident_type")
    private String accidentType;

    @TableField("severity_level")
    private String severityLevel;

    @TableField("accident_description")
    private String accidentDescription;

    @TableField("injury_description")
    private String injuryDescription;

    @TableField("property_loss_amount")
    private BigDecimal propertyLossAmount;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("responsibility_type")
    private String responsibilityType;

    @TableField("handling_status")
    private String handlingStatus;

    @TableField("investigation_result")
    private String investigationResult;

    @TableField("corrective_action")
    private String correctiveAction;

    @TableField("handled_by")
    private Long handledBy;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("remark")
    private String remark;

    @TableField("reported_by")
    private Long reportedBy;

    @TableField("reported_at")
    private LocalDateTime reportedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getAccidentNo() { return accidentNo; }
    public void setAccidentNo(String accidentNo) { this.accidentNo = accidentNo; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public LocalDateTime getAccidentAt() { return accidentAt; }
    public void setAccidentAt(LocalDateTime accidentAt) { this.accidentAt = accidentAt; }
    public String getAccidentLocation() { return accidentLocation; }
    public void setAccidentLocation(String accidentLocation) { this.accidentLocation = accidentLocation; }
    public String getAccidentType() { return accidentType; }
    public void setAccidentType(String accidentType) { this.accidentType = accidentType; }
    public String getSeverityLevel() { return severityLevel; }
    public void setSeverityLevel(String severityLevel) { this.severityLevel = severityLevel; }
    public String getAccidentDescription() { return accidentDescription; }
    public void setAccidentDescription(String accidentDescription) { this.accidentDescription = accidentDescription; }
    public String getInjuryDescription() { return injuryDescription; }
    public void setInjuryDescription(String injuryDescription) { this.injuryDescription = injuryDescription; }
    public BigDecimal getPropertyLossAmount() { return propertyLossAmount; }
    public void setPropertyLossAmount(BigDecimal propertyLossAmount) { this.propertyLossAmount = propertyLossAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getResponsibilityType() { return responsibilityType; }
    public void setResponsibilityType(String responsibilityType) { this.responsibilityType = responsibilityType; }
    public String getHandlingStatus() { return handlingStatus; }
    public void setHandlingStatus(String handlingStatus) { this.handlingStatus = handlingStatus; }
    public String getInvestigationResult() { return investigationResult; }
    public void setInvestigationResult(String investigationResult) { this.investigationResult = investigationResult; }
    public String getCorrectiveAction() { return correctiveAction; }
    public void setCorrectiveAction(String correctiveAction) { this.correctiveAction = correctiveAction; }
    public Long getHandledBy() { return handledBy; }
    public void setHandledBy(Long handledBy) { this.handledBy = handledBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getReportedBy() { return reportedBy; }
    public void setReportedBy(Long reportedBy) { this.reportedBy = reportedBy; }
    public LocalDateTime getReportedAt() { return reportedAt; }
    public void setReportedAt(LocalDateTime reportedAt) { this.reportedAt = reportedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
