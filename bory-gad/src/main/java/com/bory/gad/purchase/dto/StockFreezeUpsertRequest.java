package com.bory.gad.purchase.dto;

import java.math.BigDecimal;

/** 库存冻结请求（冻结原因与数量必填）。 */
public class StockFreezeUpsertRequest {

    private Long companyId;

    private Long itemId;

    private Long locationId;

    private String lotNo;

    private BigDecimal freezeQty;

    /** COUNT/QUALITY/EXCEPTION/MANUAL/OTHER */
    private String sourceType;

    private Long sourceBusinessId;

    private String freezeReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public BigDecimal getFreezeQty() { return freezeQty; }
    public void setFreezeQty(BigDecimal freezeQty) { this.freezeQty = freezeQty; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getFreezeReason() { return freezeReason; }
    public void setFreezeReason(String freezeReason) { this.freezeReason = freezeReason; }
}
