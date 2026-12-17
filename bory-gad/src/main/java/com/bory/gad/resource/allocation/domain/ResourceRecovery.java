package com.bory.gad.resource.allocation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD办公资源回收记录（gad_resource_recovery）。
 */
@TableName("gad_resource_recovery")
public class ResourceRecovery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("recovery_no")
    private String recoveryNo;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("allocation_id")
    private Long allocationId;

    @TableField("recovery_type")
    private String recoveryType;

    @TableField("recovery_reason")
    private String recoveryReason;

    @TableField("recovery_location_id")
    private Long recoveryLocationId;

    @TableField("resource_condition")
    private String resourceCondition;

    @TableField("status")
    private String status;

    @TableField("recovered_by")
    private Long recoveredBy;

    @TableField("recovered_at")
    private LocalDateTime recoveredAt;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRecoveryNo() { return recoveryNo; }
    public void setRecoveryNo(String recoveryNo) { this.recoveryNo = recoveryNo; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public String getRecoveryType() { return recoveryType; }
    public void setRecoveryType(String recoveryType) { this.recoveryType = recoveryType; }
    public String getRecoveryReason() { return recoveryReason; }
    public void setRecoveryReason(String recoveryReason) { this.recoveryReason = recoveryReason; }
    public Long getRecoveryLocationId() { return recoveryLocationId; }
    public void setRecoveryLocationId(Long recoveryLocationId) { this.recoveryLocationId = recoveryLocationId; }
    public String getResourceCondition() { return resourceCondition; }
    public void setResourceCondition(String resourceCondition) { this.resourceCondition = resourceCondition; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getRecoveredBy() { return recoveredBy; }
    public void setRecoveredBy(Long recoveredBy) { this.recoveredBy = recoveredBy; }
    public LocalDateTime getRecoveredAt() { return recoveredAt; }
    public void setRecoveredAt(LocalDateTime recoveredAt) { this.recoveredAt = recoveredAt; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
