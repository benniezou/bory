package com.bory.gad.affair.service.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 行政服务申请新增/修改请求（草稿保存）。 */
public class ServiceRequestUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long serviceItemId;

    private Long departmentId;

    private String departmentName;

    private String contactMobile;

    private String requestTitle;

    private String requestDescription;

    private String priority;

    private LocalDateTime requestedAt;

    private LocalDateTime expectedCompleteAt;

    private Long locationId;

    private String locationSnapshot;

    private String remark;

    private List<ServiceRequestLineInput> lines;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getServiceItemId() { return serviceItemId; }
    public void setServiceItemId(Long serviceItemId) { this.serviceItemId = serviceItemId; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getContactMobile() { return contactMobile; }
    public void setContactMobile(String contactMobile) { this.contactMobile = contactMobile; }
    public String getRequestTitle() { return requestTitle; }
    public void setRequestTitle(String requestTitle) { this.requestTitle = requestTitle; }
    public String getRequestDescription() { return requestDescription; }
    public void setRequestDescription(String requestDescription) { this.requestDescription = requestDescription; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public LocalDateTime getExpectedCompleteAt() { return expectedCompleteAt; }
    public void setExpectedCompleteAt(LocalDateTime expectedCompleteAt) { this.expectedCompleteAt = expectedCompleteAt; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLocationSnapshot() { return locationSnapshot; }
    public void setLocationSnapshot(String locationSnapshot) { this.locationSnapshot = locationSnapshot; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<ServiceRequestLineInput> getLines() { return lines; }
    public void setLines(List<ServiceRequestLineInput> lines) { this.lines = lines; }
}
