package com.bory.gad.affair.lostfound.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 失物招领记录新增/修改请求（仅 REGISTERED 状态可修改）。 */
public class LostFoundRecordUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private String recordType;

    private String itemCategory;

    private String itemName;

    private String itemDescription;

    private Long foundLocationId;

    private String foundLocationSnapshot;

    private LocalDateTime foundAt;

    private Long ownerEmployeeId;

    private String ownerName;

    private LocalDate retentionUntil;

    private Long fileRelationId;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getRecordType() { return recordType; }
    public void setRecordType(String recordType) { this.recordType = recordType; }
    public String getItemCategory() { return itemCategory; }
    public void setItemCategory(String itemCategory) { this.itemCategory = itemCategory; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemDescription() { return itemDescription; }
    public void setItemDescription(String itemDescription) { this.itemDescription = itemDescription; }
    public Long getFoundLocationId() { return foundLocationId; }
    public void setFoundLocationId(Long foundLocationId) { this.foundLocationId = foundLocationId; }
    public String getFoundLocationSnapshot() { return foundLocationSnapshot; }
    public void setFoundLocationSnapshot(String foundLocationSnapshot) { this.foundLocationSnapshot = foundLocationSnapshot; }
    public LocalDateTime getFoundAt() { return foundAt; }
    public void setFoundAt(LocalDateTime foundAt) { this.foundAt = foundAt; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public LocalDate getRetentionUntil() { return retentionUntil; }
    public void setRetentionUntil(LocalDate retentionUntil) { this.retentionUntil = retentionUntil; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
