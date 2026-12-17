package com.bory.gad.affair.lostfound.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 失物认领申请（表 gad_lost_found_claim，GAD-09.19）。
 *
 * <p>claim_status：SUBMITTED → VERIFIED → APPROVED / REJECTED；APPROVED → DELIVERED →（认领人确认）；
 * SUBMITTED/VERIFIED → CANCELLED。同公司下 claim_no 唯一；同一失物记录同时仅允许一条进行中的认领申请。
 */
@TableName("gad_lost_found_claim")
public class LostFoundClaim implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("claim_no")
    private String claimNo;

    @TableField("lost_found_id")
    private Long lostFoundId;

    @TableField("claimant_employee_id")
    private Long claimantEmployeeId;

    @TableField("claimant_name")
    private String claimantName;

    @TableField("claimant_department_id")
    private Long claimantDepartmentId;

    @TableField("claim_description")
    private String claimDescription;

    @TableField("identity_verified")
    private Integer identityVerified;

    @TableField("verification_by")
    private Long verificationBy;

    @TableField("verification_at")
    private LocalDateTime verificationAt;

    @TableField("claim_status")
    private String claimStatus;

    @TableField("review_result")
    private String reviewResult;

    @TableField("reviewed_by")
    private Long reviewedBy;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("delivered_by")
    private Long deliveredBy;

    @TableField("delivered_at")
    private LocalDateTime deliveredAt;

    @TableField("claimant_confirmed")
    private Integer claimantConfirmed;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getClaimNo() { return claimNo; }
    public void setClaimNo(String claimNo) { this.claimNo = claimNo; }
    public Long getLostFoundId() { return lostFoundId; }
    public void setLostFoundId(Long lostFoundId) { this.lostFoundId = lostFoundId; }
    public Long getClaimantEmployeeId() { return claimantEmployeeId; }
    public void setClaimantEmployeeId(Long claimantEmployeeId) { this.claimantEmployeeId = claimantEmployeeId; }
    public String getClaimantName() { return claimantName; }
    public void setClaimantName(String claimantName) { this.claimantName = claimantName; }
    public Long getClaimantDepartmentId() { return claimantDepartmentId; }
    public void setClaimantDepartmentId(Long claimantDepartmentId) { this.claimantDepartmentId = claimantDepartmentId; }
    public String getClaimDescription() { return claimDescription; }
    public void setClaimDescription(String claimDescription) { this.claimDescription = claimDescription; }
    public Integer getIdentityVerified() { return identityVerified; }
    public void setIdentityVerified(Integer identityVerified) { this.identityVerified = identityVerified; }
    public Long getVerificationBy() { return verificationBy; }
    public void setVerificationBy(Long verificationBy) { this.verificationBy = verificationBy; }
    public LocalDateTime getVerificationAt() { return verificationAt; }
    public void setVerificationAt(LocalDateTime verificationAt) { this.verificationAt = verificationAt; }
    public String getClaimStatus() { return claimStatus; }
    public void setClaimStatus(String claimStatus) { this.claimStatus = claimStatus; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public Long getDeliveredBy() { return deliveredBy; }
    public void setDeliveredBy(Long deliveredBy) { this.deliveredBy = deliveredBy; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
    public Integer getClaimantConfirmed() { return claimantConfirmed; }
    public void setClaimantConfirmed(Integer claimantConfirmed) { this.claimantConfirmed = claimantConfirmed; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
