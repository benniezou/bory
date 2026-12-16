package com.bory.gad.visitor.dto;

/** 访客敏感资料访问日志查询条件（companyId 必传）。 */
public class VisitorDataAccessQuery {

    private Long companyId;

    private Long visitorId;

    private String dataType;

    private String accessAction;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getVisitorId() { return visitorId; }
    public void setVisitorId(Long visitorId) { this.visitorId = visitorId; }
    public String getDataType() { return dataType; }
    public void setDataType(String dataType) { this.dataType = dataType; }
    public String getAccessAction() { return accessAction; }
    public void setAccessAction(String accessAction) { this.accessAction = accessAction; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
