package com.bory.gad.vehicle.cost.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 车辆费用登记列表查询条件。 */
public class VehicleExpenseQuery {

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private String expenseType;

    private String status;

    private String gad10CollectStatus;

    /** 匹配费用编号/费用说明 */
    private String keyword;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getGad10CollectStatus() { return gad10CollectStatus; }
    public void setGad10CollectStatus(String gad10CollectStatus) { this.gad10CollectStatus = gad10CollectStatus; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    private long pageNum = 1L;
    private long pageSize = 10L;
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
