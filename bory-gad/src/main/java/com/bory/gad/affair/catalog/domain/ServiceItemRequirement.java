package com.bory.gad.affair.catalog.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政服务项目办理要求（表 gad_service_item_requirement，GAD-09.2）。
 *
 * <p>按 service_item_id 归属服务项目；整体替换维护（先删后插），无公司字段，随项目归属隔离。
 */
@TableName("gad_service_item_requirement")
public class ServiceItemRequirement implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("service_item_id")
    private Long serviceItemId;

    @TableField("requirement_type")
    private String requirementType;

    @TableField("requirement_name")
    private String requirementName;

    @TableField("requirement_desc")
    private String requirementDesc;

    @TableField("is_required")
    private Integer isRequired;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getServiceItemId() { return serviceItemId; }
    public void setServiceItemId(Long serviceItemId) { this.serviceItemId = serviceItemId; }
    public String getRequirementType() { return requirementType; }
    public void setRequirementType(String requirementType) { this.requirementType = requirementType; }
    public String getRequirementName() { return requirementName; }
    public void setRequirementName(String requirementName) { this.requirementName = requirementName; }
    public String getRequirementDesc() { return requirementDesc; }
    public void setRequirementDesc(String requirementDesc) { this.requirementDesc = requirementDesc; }
    public Integer getIsRequired() { return isRequired; }
    public void setIsRequired(Integer isRequired) { this.isRequired = isRequired; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
