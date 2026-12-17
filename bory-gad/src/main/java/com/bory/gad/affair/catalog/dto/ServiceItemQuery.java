package com.bory.gad.affair.catalog.dto;

/** 行政服务项目列表查询条件。 */
public class ServiceItemQuery {

    private Long companyId;

    private Long categoryId;

    private String status;

    private String serviceChannel;

    /** 匹配服务编码/服务名称 */
    private String keyword;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getServiceChannel() { return serviceChannel; }
    public void setServiceChannel(String serviceChannel) { this.serviceChannel = serviceChannel; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
