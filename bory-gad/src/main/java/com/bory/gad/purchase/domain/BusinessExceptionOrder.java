package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 采购业务异常工单（表 gad_business_exception，GAD-02.1.10）。
 *
 * <p>单一主链 {@code OPEN→ASSIGNED→PROCESSING→RESOLVED→PENDING_REVIEW→CLOSED}，
 * 审核退回走 {@code RETURNED}；重开是动作（写 {@code gad_exception_action}）+
 * {@code reopenCount} 自增，不设常驻 REOPENED 状态，关闭历史（closedBy/closedAt）保留不清空。
 */
@TableName("gad_business_exception")
public class BusinessExceptionOrder implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    /** 异常编号 GAD-EX-XXXXXX，全局流水、不回收 */
    @TableField("exception_no")
    private String exceptionNo;

    @TableField("domain_code")
    private String domainCode;

    /** EX-01~EX-08 */
    @TableField("exception_type")
    private String exceptionType;

    /** LOW / MEDIUM / HIGH / CRITICAL */
    @TableField("severity")
    private String severity;

    @TableField("due_date")
    private LocalDate dueDate;

    @TableField("overdue_days")
    private Integer overdueDays;

    @TableField("escalation_level")
    private Integer escalationLevel;

    @TableField("escalated_at")
    private LocalDateTime escalatedAt;

    @TableField("source_type")
    private String sourceType;

    @TableField("source_id")
    private Long sourceId;

    @TableField("source_line_id")
    private Long sourceLineId;

    @TableField("exception_title")
    private String exceptionTitle;

    @TableField("exception_detail")
    private String exceptionDetail;

    @TableField("evidence_snapshot")
    private String evidenceSnapshot;

    /** OPEN/ASSIGNED/PROCESSING/RESOLVED/PENDING_REVIEW/RETURNED/CLOSED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("assigned_to")
    private Long assignedTo;

    @TableField("org_id")
    private Long orgId;

    @TableField("assigned_at")
    private LocalDateTime assignedAt;

    @TableField("resolution")
    private String resolution;

    /** CORRECTED/REVERSED/WAIVED/CLOSED_WITH_NOTE/OTHER */
    @TableField("resolution_type")
    private String resolutionType;

    @TableField("attachment_refs")
    private String attachmentRefs;

    @TableField("reopen_count")
    private Integer reopenCount;

    @TableField("resolved_by")
    private Long resolvedBy;

    @TableField("resolved_at")
    private LocalDateTime resolvedAt;

    @TableField("verified_by")
    private Long verifiedBy;

    @TableField("verified_at")
    private LocalDateTime verifiedAt;

    @TableField("closed_by")
    private Long closedBy;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getExceptionNo() { return exceptionNo; }
    public void setExceptionNo(String exceptionNo) { this.exceptionNo = exceptionNo; }
    public String getDomainCode() { return domainCode; }
    public void setDomainCode(String domainCode) { this.domainCode = domainCode; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public Integer getOverdueDays() { return overdueDays; }
    public void setOverdueDays(Integer overdueDays) { this.overdueDays = overdueDays; }
    public Integer getEscalationLevel() { return escalationLevel; }
    public void setEscalationLevel(Integer escalationLevel) { this.escalationLevel = escalationLevel; }
    public LocalDateTime getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(LocalDateTime escalatedAt) { this.escalatedAt = escalatedAt; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getExceptionTitle() { return exceptionTitle; }
    public void setExceptionTitle(String exceptionTitle) { this.exceptionTitle = exceptionTitle; }
    public String getExceptionDetail() { return exceptionDetail; }
    public void setExceptionDetail(String exceptionDetail) { this.exceptionDetail = exceptionDetail; }
    public String getEvidenceSnapshot() { return evidenceSnapshot; }
    public void setEvidenceSnapshot(String evidenceSnapshot) { this.evidenceSnapshot = evidenceSnapshot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getResolutionType() { return resolutionType; }
    public void setResolutionType(String resolutionType) { this.resolutionType = resolutionType; }
    public String getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(String attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public Integer getReopenCount() { return reopenCount; }
    public void setReopenCount(Integer reopenCount) { this.reopenCount = reopenCount; }
    public Long getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(Long resolvedBy) { this.resolvedBy = resolvedBy; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
