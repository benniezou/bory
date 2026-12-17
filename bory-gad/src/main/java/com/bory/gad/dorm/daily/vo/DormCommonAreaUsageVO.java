package com.bory.gad.dorm.daily.vo;

/** 宿舍公共区域使用记录视图（ID/时间统一按字符串输出，避免 JS 精度损失）。 */
public class DormCommonAreaUsageVO {

    private String id;
    private String companyId;
    private String usageNo;
    private String buildingId;
    private String locationId;
    private String areaName;
    private String applicantEmployeeId;
    private String plannedStartAt;
    private String plannedEndAt;
    private String actualStartAt;
    private String actualEndAt;
    private String usagePurpose;
    private String status;
    private String confirmedBy;
    private String confirmedAt;
    private String remark;
    private String createdAt;
    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getUsageNo() { return usageNo; }
    public void setUsageNo(String usageNo) { this.usageNo = usageNo; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getAreaName() { return areaName; }
    public void setAreaName(String areaName) { this.areaName = areaName; }
    public String getApplicantEmployeeId() { return applicantEmployeeId; }
    public void setApplicantEmployeeId(String applicantEmployeeId) { this.applicantEmployeeId = applicantEmployeeId; }
    public String getPlannedStartAt() { return plannedStartAt; }
    public void setPlannedStartAt(String plannedStartAt) { this.plannedStartAt = plannedStartAt; }
    public String getPlannedEndAt() { return plannedEndAt; }
    public void setPlannedEndAt(String plannedEndAt) { this.plannedEndAt = plannedEndAt; }
    public String getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(String actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(String actualEndAt) { this.actualEndAt = actualEndAt; }
    public String getUsagePurpose() { return usagePurpose; }
    public void setUsagePurpose(String usagePurpose) { this.usagePurpose = usagePurpose; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
