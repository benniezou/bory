package com.bory.gad.resource.allocation.dto;

/** 办公资源正式分配关系列表查询条件。 */
public class ResourceAllocationQuery {

    private Long companyId;

    private Long resourceId;

    /** PENDING/ACTIVE/EXPIRED/RECALLED/CLOSED */
    private String status;

    /** COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/MULTI_DEPARTMENT */
    private String targetType;

    private Long targetDeptId;

    private Long targetEmployeeId;

    /** 匹配分配单号 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetDeptId() { return targetDeptId; }
    public void setTargetDeptId(Long targetDeptId) { this.targetDeptId = targetDeptId; }
    public Long getTargetEmployeeId() { return targetEmployeeId; }
    public void setTargetEmployeeId(Long targetEmployeeId) { this.targetEmployeeId = targetEmployeeId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
