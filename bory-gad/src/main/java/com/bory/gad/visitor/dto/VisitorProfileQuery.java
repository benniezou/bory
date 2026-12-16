package com.bory.gad.visitor.dto;

/** 访客档案列表查询条件（companyId 必传，服务端只做范围收窄不放宽）。 */
public class VisitorProfileQuery {

    private Long companyId;

    /** 访客姓名 / 访客编码 / 所属单位 关键字 */
    private String keyword;

    private String visitorCategory;

    private String visitorStatus;

    private String source;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getVisitorCategory() { return visitorCategory; }
    public void setVisitorCategory(String visitorCategory) { this.visitorCategory = visitorCategory; }
    public String getVisitorStatus() { return visitorStatus; }
    public void setVisitorStatus(String visitorStatus) { this.visitorStatus = visitorStatus; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
