package com.bory.gad.resource.allocation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * GAD办公资源分配申请明细（gad_resource_allocation_application_line）。
 */
@TableName("gad_resource_allocation_application_line")
public class ResourceAllocationApplicationLine implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("application_id")
    private Long applicationId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("management_mode")
    private String managementMode;

    @TableField("requested_qty")
    private BigDecimal requestedQty;

    @TableField("approved_qty")
    private BigDecimal approvedQty;

    @TableField("resource_code_snapshot")
    private String resourceCodeSnapshot;

    @TableField("resource_name_snapshot")
    private String resourceNameSnapshot;

    @TableField("category_id")
    private Long categoryId;

    @TableField("current_status_snapshot")
    private String currentStatusSnapshot;

    @TableField("current_location_snapshot")
    private Long currentLocationSnapshot;

    @TableField("line_status")
    private String lineStatus;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getManagementMode() { return managementMode; }
    public void setManagementMode(String managementMode) { this.managementMode = managementMode; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = requestedQty; }
    public BigDecimal getApprovedQty() { return approvedQty; }
    public void setApprovedQty(BigDecimal approvedQty) { this.approvedQty = approvedQty; }
    public String getResourceCodeSnapshot() { return resourceCodeSnapshot; }
    public void setResourceCodeSnapshot(String resourceCodeSnapshot) { this.resourceCodeSnapshot = resourceCodeSnapshot; }
    public String getResourceNameSnapshot() { return resourceNameSnapshot; }
    public void setResourceNameSnapshot(String resourceNameSnapshot) { this.resourceNameSnapshot = resourceNameSnapshot; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getCurrentStatusSnapshot() { return currentStatusSnapshot; }
    public void setCurrentStatusSnapshot(String currentStatusSnapshot) { this.currentStatusSnapshot = currentStatusSnapshot; }
    public Long getCurrentLocationSnapshot() { return currentLocationSnapshot; }
    public void setCurrentLocationSnapshot(Long currentLocationSnapshot) { this.currentLocationSnapshot = currentLocationSnapshot; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
