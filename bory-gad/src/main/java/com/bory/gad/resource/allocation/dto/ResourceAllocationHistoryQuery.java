package com.bory.gad.resource.allocation.dto;

/** 办公资源分配历史列表查询条件。 */
public class ResourceAllocationHistoryQuery {

    private Long companyId;

    private Long resourceId;

    private Long allocationId;

    /** ALLOCATE/CHANGE/TRANSFER/RECALL/EXPIRE/CLOSE */
    private String changeType;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
