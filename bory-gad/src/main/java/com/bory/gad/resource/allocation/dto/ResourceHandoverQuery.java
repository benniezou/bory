package com.bory.gad.resource.allocation.dto;

/** 办公资源交接单列表查询条件。 */
public class ResourceHandoverQuery {

    private Long companyId;

    /** PERSON_CHANGE/DEPT_CHANGE/RESPONSIBILITY_CHANGE/RETURN */
    private String handoverType;

    /** DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED */
    private String status;

    /** 匹配交接单号/交接原因 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getHandoverType() { return handoverType; }
    public void setHandoverType(String handoverType) { this.handoverType = handoverType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
