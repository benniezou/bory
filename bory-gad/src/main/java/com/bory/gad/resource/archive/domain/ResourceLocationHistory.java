package com.bory.gad.resource.archive.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD办公资源地点历史（gad_resource_location_history）。
 */
@TableName("gad_resource_location_history")
public class ResourceLocationHistory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("resource_id")
    private Long resourceId;

    @TableField("location_role")
    private String locationRole;

    @TableField("before_location_id")
    private Long beforeLocationId;

    @TableField("after_location_id")
    private Long afterLocationId;

    @TableField("change_reason")
    private String changeReason;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("confirmer_id")
    private Long confirmerId;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("effective_at")
    private LocalDateTime effectiveAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getLocationRole() { return locationRole; }
    public void setLocationRole(String locationRole) { this.locationRole = locationRole; }
    public Long getBeforeLocationId() { return beforeLocationId; }
    public void setBeforeLocationId(Long beforeLocationId) { this.beforeLocationId = beforeLocationId; }
    public Long getAfterLocationId() { return afterLocationId; }
    public void setAfterLocationId(Long afterLocationId) { this.afterLocationId = afterLocationId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public Long getConfirmerId() { return confirmerId; }
    public void setConfirmerId(Long confirmerId) { this.confirmerId = confirmerId; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
