package com.bory.gad.vehicle.operation.vo;

/** 车辆计量记录出参。 */
public class VehicleMeterRecordVO {

    private String id;

    private String companyId;

    private String siteId;

    private String vehicleId;

    private String tripId;

    private String recordNo;

    private String recordType;

    private String recordedAt;

    private String mileageValue;

    private String operatingHoursValue;

    private String mileageDelta;

    private String operatingHoursDelta;

    private String sourceType;

    private String sourceReference;

    private String correctionReason;

    private String recordedBy;

    private String confirmedBy;

    private String confirmedAt;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
    public String getTripId() { return tripId; }
    public void setTripId(String tripId) { this.tripId = tripId; }
    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }
    public String getRecordType() { return recordType; }
    public void setRecordType(String recordType) { this.recordType = recordType; }
    public String getRecordedAt() { return recordedAt; }
    public void setRecordedAt(String recordedAt) { this.recordedAt = recordedAt; }
    public String getMileageValue() { return mileageValue; }
    public void setMileageValue(String mileageValue) { this.mileageValue = mileageValue; }
    public String getOperatingHoursValue() { return operatingHoursValue; }
    public void setOperatingHoursValue(String operatingHoursValue) { this.operatingHoursValue = operatingHoursValue; }
    public String getMileageDelta() { return mileageDelta; }
    public void setMileageDelta(String mileageDelta) { this.mileageDelta = mileageDelta; }
    public String getOperatingHoursDelta() { return operatingHoursDelta; }
    public void setOperatingHoursDelta(String operatingHoursDelta) { this.operatingHoursDelta = operatingHoursDelta; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceReference() { return sourceReference; }
    public void setSourceReference(String sourceReference) { this.sourceReference = sourceReference; }
    public String getCorrectionReason() { return correctionReason; }
    public void setCorrectionReason(String correctionReason) { this.correctionReason = correctionReason; }
    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
