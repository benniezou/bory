package com.bory.gad.vehicle.operation.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 车辆计量记录新增请求。 */
public class VehicleMeterCreateRequest {

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private Long tripId;

    private String recordType;

    private LocalDateTime recordedAt;

    private BigDecimal mileageValue;

    private BigDecimal operatingHoursValue;

    private String sourceType;

    private String sourceReference;

    private String correctionReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public String getRecordType() { return recordType; }
    public void setRecordType(String recordType) { this.recordType = recordType; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
    public BigDecimal getMileageValue() { return mileageValue; }
    public void setMileageValue(BigDecimal mileageValue) { this.mileageValue = mileageValue; }
    public BigDecimal getOperatingHoursValue() { return operatingHoursValue; }
    public void setOperatingHoursValue(BigDecimal operatingHoursValue) { this.operatingHoursValue = operatingHoursValue; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceReference() { return sourceReference; }
    public void setSourceReference(String sourceReference) { this.sourceReference = sourceReference; }
    public String getCorrectionReason() { return correctionReason; }
    public void setCorrectionReason(String correctionReason) { this.correctionReason = correctionReason; }
}
