package com.bory.gad.resource.archive.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD办公资源批量管理扩展（gad_resource_batch）。
 */
@TableName("gad_resource_batch")
public class ResourceBatch implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("batch_no")
    private String batchNo;

    @TableField("total_qty")
    private BigDecimal totalQty;

    @TableField("available_qty")
    private BigDecimal availableQty;

    @TableField("assigned_qty")
    private BigDecimal assignedQty;

    @TableField("borrowed_qty")
    private BigDecimal borrowedQty;

    @TableField("maintenance_qty")
    private BigDecimal maintenanceQty;

    @TableField("scrapped_qty")
    private BigDecimal scrappedQty;

    @TableField("unit_code")
    private String unitCode;

    @TableField("version_no")
    private Long versionNo;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getBatchNo() { return batchNo; }
    public void setBatchNo(String batchNo) { this.batchNo = batchNo; }
    public BigDecimal getTotalQty() { return totalQty; }
    public void setTotalQty(BigDecimal totalQty) { this.totalQty = totalQty; }
    public BigDecimal getAvailableQty() { return availableQty; }
    public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }
    public BigDecimal getAssignedQty() { return assignedQty; }
    public void setAssignedQty(BigDecimal assignedQty) { this.assignedQty = assignedQty; }
    public BigDecimal getBorrowedQty() { return borrowedQty; }
    public void setBorrowedQty(BigDecimal borrowedQty) { this.borrowedQty = borrowedQty; }
    public BigDecimal getMaintenanceQty() { return maintenanceQty; }
    public void setMaintenanceQty(BigDecimal maintenanceQty) { this.maintenanceQty = maintenanceQty; }
    public BigDecimal getScrappedQty() { return scrappedQty; }
    public void setScrappedQty(BigDecimal scrappedQty) { this.scrappedQty = scrappedQty; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public Long getVersionNo() { return versionNo; }
    public void setVersionNo(Long versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
