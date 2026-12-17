package com.bory.gad.vehicle.safety.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆违章记录新增/修改请求。 */
public class VehicleViolationUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private Long driverId;

    private Long tripId;

    private LocalDateTime violationAt;

    private String violationLocation;

    private String violationType;

    private String violationDescription;

    private BigDecimal penaltyAmount;

    private String currencyCode;

    private Integer penaltyPoints;

    private String responsibilityType;

    private Long expenseId;

    private Long fileRelationId;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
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
    public Long getExpenseId() { return expenseId; }
    public void setExpenseId(Long expenseId) { this.expenseId = expenseId; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
