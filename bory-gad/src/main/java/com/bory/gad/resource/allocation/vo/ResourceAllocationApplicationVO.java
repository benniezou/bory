package com.bory.gad.resource.allocation.vo;

import java.util.List;

/** 办公资源分配申请视图。 */
public class ResourceAllocationApplicationVO {

    private String id;

    private String companyId;

    private String applicationNo;

    private String applicationType;

    private String applicantId;

    private String applicantDeptId;

    private String targetType;

    private String targetDeptId;

    private String targetEmployeeId;

    private String targetLocationId;

    private String purpose;

    private String expectedStartAt;

    private String expectedEndAt;

    private String status;

    private String submittedAt;

    private String reviewerId;

    private String reviewedAt;

    private String reviewResult;

    private String reviewComment;

    private String confirmedAt;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedBy;

    private String updatedAt;

    /** 申请明细（仅详情返回） */
    private List<ResourceAllocationApplicationLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public String getApplicantId() { return applicantId; }
    public void setApplicantId(String applicantId) { this.applicantId = applicantId; }
    public String getApplicantDeptId() { return applicantDeptId; }
    public void setApplicantDeptId(String applicantDeptId) { this.applicantDeptId = applicantDeptId; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getTargetDeptId() { return targetDeptId; }
    public void setTargetDeptId(String targetDeptId) { this.targetDeptId = targetDeptId; }
    public String getTargetEmployeeId() { return targetEmployeeId; }
    public void setTargetEmployeeId(String targetEmployeeId) { this.targetEmployeeId = targetEmployeeId; }
    public String getTargetLocationId() { return targetLocationId; }
    public void setTargetLocationId(String targetLocationId) { this.targetLocationId = targetLocationId; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public String getExpectedStartAt() { return expectedStartAt; }
    public void setExpectedStartAt(String expectedStartAt) { this.expectedStartAt = expectedStartAt; }
    public String getExpectedEndAt() { return expectedEndAt; }
    public void setExpectedEndAt(String expectedEndAt) { this.expectedEndAt = expectedEndAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(String submittedAt) { this.submittedAt = submittedAt; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<ResourceAllocationApplicationLineVO> getLines() { return lines; }
    public void setLines(List<ResourceAllocationApplicationLineVO> lines) { this.lines = lines; }
}
