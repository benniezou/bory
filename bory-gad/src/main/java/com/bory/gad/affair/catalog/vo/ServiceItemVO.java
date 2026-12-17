package com.bory.gad.affair.catalog.vo;

import java.math.BigDecimal;
import java.util.List;

/** 行政服务项目视图（详情附带办理要求列表）。 */
public class ServiceItemVO {

    private String id;

    private String companyId;

    private String serviceCode;

    private String serviceName;

    private String categoryId;

    private String serviceDescription;

    private String serviceChannel;

    private String handlingDepartmentId;

    private String defaultHandlerId;

    private BigDecimal expectedHours;

    private Integer requireConfirmation;

    private Integer requireReview;

    private String status;

    private Integer sortOrder;

    private String remark;

    private String createdBy;

    private String createdAt;

    private String updatedAt;

    private List<ServiceItemRequirementVO> requirements;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getServiceCode() { return serviceCode; }
    public void setServiceCode(String serviceCode) { this.serviceCode = serviceCode; }
    public String getServiceName() { return serviceName; }
    public void setServiceName(String serviceName) { this.serviceName = serviceName; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public String getServiceDescription() { return serviceDescription; }
    public void setServiceDescription(String serviceDescription) { this.serviceDescription = serviceDescription; }
    public String getServiceChannel() { return serviceChannel; }
    public void setServiceChannel(String serviceChannel) { this.serviceChannel = serviceChannel; }
    public String getHandlingDepartmentId() { return handlingDepartmentId; }
    public void setHandlingDepartmentId(String handlingDepartmentId) { this.handlingDepartmentId = handlingDepartmentId; }
    public String getDefaultHandlerId() { return defaultHandlerId; }
    public void setDefaultHandlerId(String defaultHandlerId) { this.defaultHandlerId = defaultHandlerId; }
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
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<ServiceItemRequirementVO> getRequirements() { return requirements; }
    public void setRequirements(List<ServiceItemRequirementVO> requirements) { this.requirements = requirements; }
}
