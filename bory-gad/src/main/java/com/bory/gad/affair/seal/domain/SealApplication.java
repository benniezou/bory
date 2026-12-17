package com.bory.gad.affair.seal.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用印申请（表 gad_seal_application，GAD-09 批次2B）。
 *
 * <p>application_status：DRAFT → SUBMITTED → APPROVED/REJECTED/RETURNED；
 * RETURNED → SUBMITTED；APPROVED → USED；DRAFT/SUBMITTED/APPROVED/RETURNED → CANCELLED。
 * 审核人不得为申请人或制单人；实际用印操作人独立于审核人与申请人。
 */
@TableName("gad_seal_application")
public class SealApplication implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("seal_application_no")
    private String sealApplicationNo;

    @TableField("seal_id")
    private Long sealId;

    @TableField("applicant_id")
    private Long applicantId;

    @TableField("applicant_name")
    private String applicantName;

    @TableField("department_id")
    private Long departmentId;

    @TableField("document_title")
    private String documentTitle;

    @TableField("document_type")
    private String documentType;

    @TableField("document_count")
    private Integer documentCount;

    @TableField("seal_count")
    private Integer sealCount;

    @TableField("usage_purpose")
    private String usagePurpose;

    @TableField("external_party")
    private String externalParty;

    @TableField("expected_use_at")
    private LocalDateTime expectedUseAt;

    @TableField("application_status")
    private String applicationStatus;

    @TableField("review_result")
    private String reviewResult;

    @TableField("review_comment")
    private String reviewComment;

    @TableField("reviewed_by")
    private Long reviewedBy;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("applicant_confirmed_at")
    private LocalDateTime applicantConfirmedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getSealApplicationNo() { return sealApplicationNo; }
    public void setSealApplicationNo(String sealApplicationNo) { this.sealApplicationNo = sealApplicationNo; }
    public Long getSealId() { return sealId; }
    public void setSealId(Long sealId) { this.sealId = sealId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDocumentTitle() { return documentTitle; }
    public void setDocumentTitle(String documentTitle) { this.documentTitle = documentTitle; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public Integer getDocumentCount() { return documentCount; }
    public void setDocumentCount(Integer documentCount) { this.documentCount = documentCount; }
    public Integer getSealCount() { return sealCount; }
    public void setSealCount(Integer sealCount) { this.sealCount = sealCount; }
    public String getUsagePurpose() { return usagePurpose; }
    public void setUsagePurpose(String usagePurpose) { this.usagePurpose = usagePurpose; }
    public String getExternalParty() { return externalParty; }
    public void setExternalParty(String externalParty) { this.externalParty = externalParty; }
    public LocalDateTime getExpectedUseAt() { return expectedUseAt; }
    public void setExpectedUseAt(LocalDateTime expectedUseAt) { this.expectedUseAt = expectedUseAt; }
    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getApplicantConfirmedAt() { return applicantConfirmedAt; }
    public void setApplicantConfirmedAt(LocalDateTime applicantConfirmedAt) { this.applicantConfirmedAt = applicantConfirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
