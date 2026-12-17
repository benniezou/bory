package com.bory.gad.resource.allocation.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 办公资源分配申请新增/修改请求（gad_resource_allocation_application）。 */
public class ResourceAllocationApplicationUpsertRequest {

    private Long companyId;

    /** LONG_TERM/TEMPORARY */
    private String applicationType;

    private Long applicantDeptId;

    /** COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/MULTI_DEPARTMENT */
    private String targetType;

    private Long targetDeptId;

    private Long targetEmployeeId;

    private Long targetLocationId;

    private String purpose;

    private LocalDateTime expectedStartAt;

    private LocalDateTime expectedEndAt;

    private String remark;

    /** 申请明细（可选；修改时非空则整单替换） */
    private List<ResourceAllocationApplicationLineRequest> lines;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public Long getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(Long applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetDeptId() { return targetDeptId; }
    public void setTargetDeptId(Long targetDeptId) { this.targetDeptId = targetDeptId; }
    public Long getTargetEmployeeId() { return targetEmployeeId; }
    public void setTargetEmployeeId(Long targetEmployeeId) { this.targetEmployeeId = targetEmployeeId; }
    public Long getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(Long targetLocationId) { this.targetLocationId = targetLocationId; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public LocalDateTime getExpectedStartAt() { return expectedStartAt; }
    public void setExpectedStartAt(LocalDateTime expectedStartAt) { this.expectedStartAt = expectedStartAt; }
    public LocalDateTime getExpectedEndAt() { return expectedEndAt; }
    public void setExpectedEndAt(LocalDateTime expectedEndAt) { this.expectedEndAt = expectedEndAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<ResourceAllocationApplicationLineRequest> getLines() { return lines; }
    public void setLines(List<ResourceAllocationApplicationLineRequest> lines) { this.lines = lines; }
}
