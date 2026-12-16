package com.bory.gad.purchase.vo;

import java.util.List;

/**
 * 异常工单出参（GAD-02.1.10 §6）。
 *
 * <p>availableActions 由服务端按状态机算出，前端不自行推断按钮；
 * 重开不是常驻状态，而是动作 + reopenCount 累加（裁决 7）。
 */
public class ExceptionVO {

    private String id;

    private String companyId;

    private String exceptionNo;

    private String domainCode;

    private String exceptionType;

    private String exceptionTypeName;

    /** LOW / MEDIUM / HIGH / CRITICAL（属性而非状态）。 */
    private String severity;

    /** OPEN / ASSIGNED / PROCESSING / RESOLVED / PENDING_REVIEW / RETURNED / CLOSED / CANCELLED。 */
    private String status;

    private String dueDate;

    /** 逾期天数：未逾期为 0，服务端按自然日算。 */
    private Integer overdueDays;

    private Integer escalationLevel;

    private String escalatedAt;

    private String sourceType;

    private String sourceId;

    private String sourceLineId;

    private String sourceNo;

    private String exceptionTitle;

    private String exceptionDetail;

    private String evidenceSnapshot;

    private String assignedTo;

    private String assignedToName;

    private String orgId;

    private String assignedAt;

    private String resolution;

    private String resolutionType;

    private List<String> attachmentRefs;

    /** 重开次数（0 表示从未重开）。 */
    private Integer reopenCount;

    private String resolvedBy;

    private String resolvedByName;

    private String resolvedAt;

    private String verifiedBy;

    private String verifiedByName;

    private String verifiedAt;

    private String closedBy;

    private String closedByName;

    private String closedAt;

    private String createdBy;

    private String createdByName;

    private String createdAt;

    private Integer version;

    /** 当前可执行动作码（服务端算）。 */
    private List<String> availableActions;

    /** 动作留痕（列表页不返回，详情返回）。 */
    private List<ExceptionActionVO> actions;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getExceptionNo() { return exceptionNo; }
    public void setExceptionNo(String exceptionNo) { this.exceptionNo = exceptionNo; }
    public String getDomainCode() { return domainCode; }
    public void setDomainCode(String domainCode) { this.domainCode = domainCode; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getExceptionTypeName() { return exceptionTypeName; }
    public void setExceptionTypeName(String exceptionTypeName) { this.exceptionTypeName = exceptionTypeName; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDueDate() { return dueDate; }
    public void setDueDate(String dueDate) { this.dueDate = dueDate; }
    public Integer getOverdueDays() { return overdueDays; }
    public void setOverdueDays(Integer overdueDays) { this.overdueDays = overdueDays; }
    public Integer getEscalationLevel() { return escalationLevel; }
    public void setEscalationLevel(Integer escalationLevel) { this.escalationLevel = escalationLevel; }
    public String getEscalatedAt() { return escalatedAt; }
    public void setEscalatedAt(String escalatedAt) { this.escalatedAt = escalatedAt; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getSourceId() { return sourceId; }
    public void setSourceId(String sourceId) { this.sourceId = sourceId; }
    public String getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(String sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getSourceNo() { return sourceNo; }
    public void setSourceNo(String sourceNo) { this.sourceNo = sourceNo; }
    public String getExceptionTitle() { return exceptionTitle; }
    public void setExceptionTitle(String exceptionTitle) { this.exceptionTitle = exceptionTitle; }
    public String getExceptionDetail() { return exceptionDetail; }
    public void setExceptionDetail(String exceptionDetail) { this.exceptionDetail = exceptionDetail; }
    public String getEvidenceSnapshot() { return evidenceSnapshot; }
    public void setEvidenceSnapshot(String evidenceSnapshot) { this.evidenceSnapshot = evidenceSnapshot; }
    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public String getAssignedToName() { return assignedToName; }
    public void setAssignedToName(String assignedToName) { this.assignedToName = assignedToName; }
    public String getOrgId() { return orgId; }
    public void setOrgId(String orgId) { this.orgId = orgId; }
    public String getAssignedAt() { return assignedAt; }
    public void setAssignedAt(String assignedAt) { this.assignedAt = assignedAt; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getResolutionType() { return resolutionType; }
    public void setResolutionType(String resolutionType) { this.resolutionType = resolutionType; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public Integer getReopenCount() { return reopenCount; }
    public void setReopenCount(Integer reopenCount) { this.reopenCount = reopenCount; }
    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }
    public String getResolvedByName() { return resolvedByName; }
    public void setResolvedByName(String resolvedByName) { this.resolvedByName = resolvedByName; }
    public String getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(String resolvedAt) { this.resolvedAt = resolvedAt; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getVerifiedByName() { return verifiedByName; }
    public void setVerifiedByName(String verifiedByName) { this.verifiedByName = verifiedByName; }
    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getClosedBy() { return closedBy; }
    public void setClosedBy(String closedBy) { this.closedBy = closedBy; }
    public String getClosedByName() { return closedByName; }
    public void setClosedByName(String closedByName) { this.closedByName = closedByName; }
    public String getClosedAt() { return closedAt; }
    public void setClosedAt(String closedAt) { this.closedAt = closedAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedByName() { return createdByName; }
    public void setCreatedByName(String createdByName) { this.createdByName = createdByName; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public List<String> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<String> availableActions) { this.availableActions = availableActions; }
    public List<ExceptionActionVO> getActions() { return actions; }
    public void setActions(List<ExceptionActionVO> actions) { this.actions = actions; }
}
