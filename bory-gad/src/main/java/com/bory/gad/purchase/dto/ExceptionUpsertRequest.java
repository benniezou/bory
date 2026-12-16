package com.bory.gad.purchase.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 异常工单新建 / 更正入参（GAD-02.1.10 §6）。
 *
 * <p>状态不在这里传：状态由各自动作端点驱动（裁决 7），防止绕过状态机直接改库。
 */
public class ExceptionUpsertRequest {

    private Long companyId;

    /** 更正时必填。 */
    private Long id;

    /** 归属业务域：SUPPLY / FINANCE / STOCK 等（字典 gad_exception_domain）。 */
    private String domainCode;

    /** EX-01 ~ EX-08。 */
    private String exceptionType;

    /** LOW / MEDIUM / HIGH / CRITICAL。 */
    private String severity;

    private LocalDate dueDate;

    /** 来源单据类型（RECONCILIATION_DIFF / PURCHASE_EXECUTION / …）。 */
    private String sourceType;

    private Long sourceId;

    private Long sourceLineId;

    private String exceptionTitle;

    private String exceptionDetail;

    /** 取证快照 JSON：登记当时把相关金额 / 状态定住，事后不可追改。 */
    private String evidenceSnapshot;

    private Long assignedTo;

    private Long orgId;

    private List<String> attachmentRefs;

    private String remark;

    private Integer version;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDomainCode() { return domainCode; }
    public void setDomainCode(String domainCode) { this.domainCode = domainCode; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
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
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }
    public List<String> getAttachmentRefs() { return attachmentRefs; }
    public void setAttachmentRefs(List<String> attachmentRefs) { this.attachmentRefs = attachmentRefs; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
}
