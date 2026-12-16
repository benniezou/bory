package com.bory.gad.purchase.dto;

/** 异常工单查询条件。 */
public class ExceptionQuery {

    private Long companyId;

    /** 标题 / 单号 模糊。 */
    private String keyword;

    private String domainCode;

    private String exceptionType;

    private String severity;

    /** OPEN / ASSIGNED / PROCESSING / RESOLVED / PENDING_REVIEW / RETURNED / CLOSED / CANCELLED。 */
    private String status;

    private Long assignedTo;

    private String sourceType;

    private Long sourceId;

    /** 1 只看逾期未结。 */
    private Integer overdueOnly;

    /** 1 只看被重开过的工单。 */
    private Integer reopenedOnly;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getDomainCode() { return domainCode; }
    public void setDomainCode(String domainCode) { this.domainCode = domainCode; }
    public String getExceptionType() { return exceptionType; }
    public void setExceptionType(String exceptionType) { this.exceptionType = exceptionType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Long assignedTo) { this.assignedTo = assignedTo; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
    public Integer getOverdueOnly() { return overdueOnly; }
    public void setOverdueOnly(Integer overdueOnly) { this.overdueOnly = overdueOnly; }
    public Integer getReopenedOnly() { return reopenedOnly; }
    public void setReopenedOnly(Integer reopenedOnly) { this.reopenedOnly = reopenedOnly; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
