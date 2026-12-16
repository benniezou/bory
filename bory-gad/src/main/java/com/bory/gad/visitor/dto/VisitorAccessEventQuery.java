package com.bory.gad.visitor.dto;

/** 通行事件列表查询条件。 */
public class VisitorAccessEventQuery {

    private Long companyId;

    private Long checkinId;

    private Long passId;

    private Long locationId;

    private String direction;

    private String accessResult;

    private String dateFrom;

    private String dateTo;

    private long pageNum = 1L;

    private long pageSize = 10L;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public Long getPassId() { return passId; }
    public void setPassId(Long passId) { this.passId = passId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getAccessResult() { return accessResult; }
    public void setAccessResult(String accessResult) { this.accessResult = accessResult; }
    public String getDateFrom() { return dateFrom; }
    public void setDateFrom(String dateFrom) { this.dateFrom = dateFrom; }
    public String getDateTo() { return dateTo; }
    public void setDateTo(String dateTo) { this.dateTo = dateTo; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
