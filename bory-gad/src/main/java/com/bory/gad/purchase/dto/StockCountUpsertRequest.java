package com.bory.gad.purchase.dto;

import java.time.LocalDateTime;

/** 盘点单新建/修改请求。 */
public class StockCountUpsertRequest {

    private Long id;

    private Long companyId;

    /** PERIODIC/TEMPORARY/SPOT */
    private String countType;

    /** COMPANY/LOCATION/CATEGORY/ITEM */
    private String countScope;

    private Long locationId;

    private Long categoryId;

    private LocalDateTime plannedAt;

    private Integer freezeStock;

    private Long ownerId;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCountType() { return countType; }
    public void setCountType(String countType) { this.countType = countType; }
    public String getCountScope() { return countScope; }
    public void setCountScope(String countScope) { this.countScope = countScope; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public LocalDateTime getPlannedAt() { return plannedAt; }
    public void setPlannedAt(LocalDateTime plannedAt) { this.plannedAt = plannedAt; }
    public Integer getFreezeStock() { return freezeStock; }
    public void setFreezeStock(Integer freezeStock) { this.freezeStock = freezeStock; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
