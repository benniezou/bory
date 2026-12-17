package com.bory.gad.vehicle.archive.vo;

/** 车辆日常安全检查记录视图。 */
public class VehicleCheckRecordVO {

    private String id;

    private String companyId;

    private String siteId;

    private String vehicleId;

    private String checkNo;

    private String checkType;

    private String checkAt;

    private String checkerId;

    private String checkerName;

    private String mileageReading;

    private String operatingHours;

    private String checkResult;

    private Integer defectCount;

    private Integer vehicleRestricted;

    private String remark;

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
    public String getCheckNo() { return checkNo; }
    public void setCheckNo(String checkNo) { this.checkNo = checkNo; }
    public String getCheckType() { return checkType; }
    public void setCheckType(String checkType) { this.checkType = checkType; }
    public String getCheckAt() { return checkAt; }
    public void setCheckAt(String checkAt) { this.checkAt = checkAt; }
    public String getCheckerId() { return checkerId; }
    public void setCheckerId(String checkerId) { this.checkerId = checkerId; }
    public String getCheckerName() { return checkerName; }
    public void setCheckerName(String checkerName) { this.checkerName = checkerName; }
    public String getMileageReading() { return mileageReading; }
    public void setMileageReading(String mileageReading) { this.mileageReading = mileageReading; }
    public String getOperatingHours() { return operatingHours; }
    public void setOperatingHours(String operatingHours) { this.operatingHours = operatingHours; }
    public String getCheckResult() { return checkResult; }
    public void setCheckResult(String checkResult) { this.checkResult = checkResult; }
    public Integer getDefectCount() { return defectCount; }
    public void setDefectCount(Integer defectCount) { this.defectCount = defectCount; }
    public Integer getVehicleRestricted() { return vehicleRestricted; }
    public void setVehicleRestricted(Integer vehicleRestricted) { this.vehicleRestricted = vehicleRestricted; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
