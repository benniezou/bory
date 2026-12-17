package com.bory.gad.affair.catalog.dto;

import java.math.BigDecimal;

/** 行政服务项目新增/修改请求。 */
public class ServiceItemUpsertRequest {

    private Long id;

    private Long companyId;

    private String serviceCode;

    private String serviceName;

    private Long categoryId;

    private String serviceDescription;

    private String serviceChannel;

    private Long handlingDepartmentId;

    private Long defaultHandlerId;

    private BigDecimal expectedHours;

    private Integer requireConfirmation;

    private Integer requireReview;

    private String status;

    private Integer sortOrder;

    private String remark;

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
}
