package com.bory.gad.affair.inspection.dto;

import java.time.LocalDate;

/** 行政巡检计划新增/修改请求。 */
public class InspectionPlanUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private String planCode;

    private String planName;

    private String inspectionType;

    private Long locationId;

    private String frequencyType;

    private Long responsibleDepartmentId;

    private Long responsibleEmployeeId;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getPlanCode() { return planCode; }
    public void setPlanCode(String planCode) { this.planCode = planCode; }
    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getFrequencyType() { return frequencyType; }
    public void setFrequencyType(String frequencyType) { this.frequencyType = frequencyType; }
    public Long getResponsibleDepartmentId() { return responsibleDepartmentId; }
    public void setResponsibleDepartmentId(Long responsibleDepartmentId) { this.responsibleDepartmentId = responsibleDepartmentId; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
