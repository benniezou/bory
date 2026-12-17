package com.bory.gad.canteen.finance.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** 餐厅日常费用分页查询。 */
public class CanteenExpenseQuery {

    private Long companyId;
    private Long canteenId;
    private String expenseType;
    private String status;
    private String gad10CollectStatus;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expenseDateFrom;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expenseDateTo;
    private String keyword;
    private long pageNum = 1L;
    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCanteenId() { return canteenId; }
    public void setCanteenId(Long canteenId) { this.canteenId = canteenId; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getGad10CollectStatus() { return gad10CollectStatus; }
    public void setGad10CollectStatus(String gad10CollectStatus) { this.gad10CollectStatus = gad10CollectStatus; }
    public LocalDate getExpenseDateFrom() { return expenseDateFrom; }
    public void setExpenseDateFrom(LocalDate expenseDateFrom) { this.expenseDateFrom = expenseDateFrom; }
    public LocalDate getExpenseDateTo() { return expenseDateTo; }
    public void setExpenseDateTo(LocalDate expenseDateTo) { this.expenseDateTo = expenseDateTo; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
