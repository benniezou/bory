package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;

/** 盘点单列表查询条件。 */
public class StockCountQuery {

    private Long companyId;

    private String status;

    private String countType;

    private String countScope;

    private Long locationId;

    private Long ownerId;

    /** 匹配单号/备注 */
    private String keyword;

    private LocalDateTime beginDate;

    private LocalDateTime endDate;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCountType() { return countType; }
    public void setCountType(String countType) { this.countType = countType; }
    public String getCountScope() { return countScope; }
    public void setCountScope(String countScope) { this.countScope = countScope; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public LocalDateTime getBeginDate() { return beginDate; }
    public void setBeginDate(LocalDateTime beginDate) { this.beginDate = beginDate; }
    public LocalDateTime getEndDate() { return endDate; }
    public void setEndDate(LocalDateTime endDate) { this.endDate = endDate; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
