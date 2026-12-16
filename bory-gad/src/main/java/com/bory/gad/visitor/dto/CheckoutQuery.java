package com.bory.gad.visitor.dto;

/** 离厂登记列表查询条件。 */
public class CheckoutQuery {

    private Long companyId;

    /** 离厂登记编号关键字 */
    private String keyword;

    private String checkoutResult;

    /** 离厂时间起 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss */
    private String dateFrom;

    /** 离厂时间止 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss */
    private String dateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public String getCheckoutResult() { return checkoutResult; }
    public void setCheckoutResult(String checkoutResult) { this.checkoutResult = checkoutResult; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
