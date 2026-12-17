package com.bory.gad.resource.allocation.dto;

/** 办公资源回收记录列表查询条件。 */
public class ResourceRecoveryQuery {

    private Long companyId;

    private Long resourceId;

    /** DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED */
    private String status;

    /** VOLUNTARY/EXPIRED/REASSIGN/EMPLOYEE_EXIT/OTHER */
    private String recoveryType;

    /** 匹配回收单号/回收原因 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRecoveryType() { return recoveryType; }
    public void setRecoveryType(String recoveryType) { this.recoveryType = recoveryType; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
