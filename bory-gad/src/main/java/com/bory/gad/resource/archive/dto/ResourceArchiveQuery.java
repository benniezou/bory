package com.bory.gad.resource.archive.dto;

/** 办公资源档案列表查询条件。 */
public class ResourceArchiveQuery {

    private Long companyId;

    private Long categoryId;

    /** INDIVIDUAL/BATCH/SHARED */
    private String managementMode;

    /** 资源生命周期状态 */
    private String status;

    /** 归属状态 */
    private String ownershipStatus;

    /** 匹配资源编码/资源名称/序列号 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getManagementMode() { return managementMode; }
    public void setManagementMode(String managementMode) { this.managementMode = managementMode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOwnershipStatus() { return ownershipStatus; }
    public void setOwnershipStatus(String ownershipStatus) { this.ownershipStatus = ownershipStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
