package com.bory.gad.resource.allocation.dto;

/** 办公资源分配申请列表查询条件。 */
public class ResourceAllocationApplicationQuery {

    private Long companyId;

    /** LONG_TERM/TEMPORARY */
    private String applicationType;

    /** COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/MULTI_DEPARTMENT */
    private String targetType;

    /** DRAFT/SUBMITTED/WITHDRAWN/APPROVED/REJECTED/RETURNED/CONFIRMED/CANCELLED */
    private String status;

    private Long applicantId;

    /** 匹配分配申请单号/用途 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
