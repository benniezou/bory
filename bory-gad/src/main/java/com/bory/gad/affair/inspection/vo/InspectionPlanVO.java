package com.bory.gad.affair.inspection.vo;

/** 行政巡检计划视图。 */
public class InspectionPlanVO {

    private String id;

    private String companyId;

    private String siteId;

    private String planCode;

    private String planName;

    private String inspectionType;

    private String locationId;

    private String frequencyType;

    private String responsibleDepartmentId;

    private String responsibleEmployeeId;

    private String effectiveFrom;

    private String effectiveTo;

    private String planStatus;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getFrequencyType() { return frequencyType; }
    public void setFrequencyType(String frequencyType) { this.frequencyType = frequencyType; }
    public String getResponsibleDepartmentId() { return responsibleDepartmentId; }
    public void setResponsibleDepartmentId(String responsibleDepartmentId) { this.responsibleDepartmentId = responsibleDepartmentId; }
    public String getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(String responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public String getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(String effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public String getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(String effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getPlanStatus() { return planStatus; }
    public void setPlanStatus(String planStatus) { this.planStatus = planStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
