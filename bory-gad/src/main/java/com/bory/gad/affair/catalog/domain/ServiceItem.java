package com.bory.gad.affair.catalog.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政服务项目（表 gad_service_item，GAD-09.2）。
 *
 * <p>同公司下 service_code 唯一；必须挂靠在启用中的服务分类下；
 * require_confirmation=1 表示处理完成需申请人确认，require_review=1 表示申请需审核。
 */
@TableName("gad_service_item")
public class ServiceItem implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("service_code")
    private String serviceCode;

    @TableField("service_name")
    private String serviceName;

    @TableField("category_id")
    private Long categoryId;

    @TableField("service_description")
    private String serviceDescription;

    @TableField("service_channel")
    private String serviceChannel;

    @TableField("handling_department_id")
    private Long handlingDepartmentId;

    @TableField("default_handler_id")
    private Long defaultHandlerId;

    @TableField("expected_hours")
    private BigDecimal expectedHours;

    @TableField("require_confirmation")
    private Integer requireConfirmation;

    @TableField("require_review")
    private Integer requireReview;

    @TableField("status")
    private String status;

    @TableField("sort_order")
    private Integer sortOrder;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getServiceCode() { return serviceCode; }
    public void setServiceCode(String serviceCode) { this.serviceCode = serviceCode; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getServiceDescription() { return serviceDescription; }
    public void setServiceDescription(String serviceDescription) { this.serviceDescription = serviceDescription; }
    public String getServiceChannel() { return serviceChannel; }
    public void setServiceChannel(String serviceChannel) { this.serviceChannel = serviceChannel; }
    public Long getHandlingDepartmentId() { return handlingDepartmentId; }
    public void setHandlingDepartmentId(Long handlingDepartmentId) { this.handlingDepartmentId = handlingDepartmentId; }
    public Long getDefaultHandlerId() { return defaultHandlerId; }
    public void setDefaultHandlerId(Long defaultHandlerId) { this.defaultHandlerId = defaultHandlerId; }
    public BigDecimal getExpectedHours() { return expectedHours; }
    public void setExpectedHours(BigDecimal expectedHours) { this.expectedHours = expectedHours; }
    public Integer getRequireConfirmation() { return requireConfirmation; }
    public void setRequireConfirmation(Integer requireConfirmation) { this.requireConfirmation = requireConfirmation; }
    public Integer getRequireReview() { return requireReview; }
    public void setRequireReview(Integer requireReview) { this.requireReview = requireReview; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getSortOrder() { return sortOrder; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
