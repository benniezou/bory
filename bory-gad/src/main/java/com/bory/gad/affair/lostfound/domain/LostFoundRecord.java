package com.bory.gad.affair.lostfound.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 失物招领记录（表 gad_lost_found_record，GAD-09.18）。
 *
 * <p>item_status：REGISTERED（已登记）→ STORED（已入库保管）→ CLAIM_PENDING（认领中）→ CLAIMED/RETURNED；
 * STORED → TRANSFERRED/DESTROYED；CLAIMED/RETURNED/TRANSFERRED/DESTROYED → CLOSED。
 * 同公司下 record_no 唯一。
 */
@TableName("gad_lost_found_record")
public class LostFoundRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("record_no")
    private String recordNo;

    @TableField("record_type")
    private String recordType;

    @TableField("item_category")
    private String itemCategory;

    @TableField("item_name")
    private String itemName;

    @TableField("item_description")
    private String itemDescription;

    @TableField("found_location_id")
    private Long foundLocationId;

    @TableField("found_location_snapshot")
    private String foundLocationSnapshot;

    @TableField("found_at")
    private LocalDateTime foundAt;

    @TableField("reported_by")
    private Long reportedBy;

    @TableField("owner_employee_id")
    private Long ownerEmployeeId;

    @TableField("owner_name")
    private String ownerName;

    @TableField("storage_location_id")
    private Long storageLocationId;

    @TableField("custodian_id")
    private Long custodianId;

    @TableField("item_status")
    private String itemStatus;

    @TableField("storage_at")
    private LocalDateTime storageAt;

    @TableField("retention_until")
    private LocalDate retentionUntil;

    @TableField("file_relation_id")
    private Long fileRelationId;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getRecordNo() { return recordNo; }
    public void setRecordNo(String recordNo) { this.recordNo = recordNo; }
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
    public Long getReportedBy() { return reportedBy; }
    public void setReportedBy(Long reportedBy) { this.reportedBy = reportedBy; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public Long getStorageLocationId() { return storageLocationId; }
    public void setStorageLocationId(Long storageLocationId) { this.storageLocationId = storageLocationId; }
    public Long getCustodianId() { return custodianId; }
    public void setCustodianId(Long custodianId) { this.custodianId = custodianId; }
    public String getItemStatus() { return itemStatus; }
    public void setItemStatus(String itemStatus) { this.itemStatus = itemStatus; }
    public LocalDateTime getStorageAt() { return storageAt; }
    public void setStorageAt(LocalDateTime storageAt) { this.storageAt = storageAt; }
    public LocalDate getRetentionUntil() { return retentionUntil; }
    public void setRetentionUntil(LocalDate retentionUntil) { this.retentionUntil = retentionUntil; }
    public Long getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(Long fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
