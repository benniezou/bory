package com.bory.gad.vehicle.operation.dto;

import java.time.LocalDateTime;

/** 公务用车申请新增/修改请求。 */
public class VehicleApplicationUpsertRequest {

    private Long id;

    private Long companyId;

    private Long siteId;

    private Long applicantId;

    private String applicantName;

    private Long departmentId;

    private String departmentName;

    private String contactMobile;

    private String applicationType;

    private String travelPurpose;

    private Integer passengerCount;

    private Long departureLocationId;

    private String departureAddress;

    private Long destinationLocationId;

    private String destinationAddress;

    private LocalDateTime plannedDepartureAt;

    private LocalDateTime plannedReturnAt;

    private Long vehicleCategoryId;

    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getApplicantName() { return applicantName; }
    public void setApplicantName(String applicantName) { this.applicantName = applicantName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getContactMobile() { return contactMobile; }
    public void setContactMobile(String contactMobile) { this.contactMobile = contactMobile; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public String getTravelPurpose() { return travelPurpose; }
    public void setTravelPurpose(String travelPurpose) { this.travelPurpose = travelPurpose; }
    public Integer getPassengerCount() { return passengerCount; }
    public void setPassengerCount(Integer passengerCount) { this.passengerCount = passengerCount; }
    public Long getDepartureLocationId() { return departureLocationId; }
    public void setDepartureLocationId(Long departureLocationId) { this.departureLocationId = departureLocationId; }
    public String getDepartureAddress() { return departureAddress; }
    public void setDepartureAddress(String departureAddress) { this.departureAddress = departureAddress; }
    public Long getDestinationLocationId() { return destinationLocationId; }
    public void setDestinationLocationId(Long destinationLocationId) { this.destinationLocationId = destinationLocationId; }
    public String getDestinationAddress() { return destinationAddress; }
    public void setDestinationAddress(String destinationAddress) { this.destinationAddress = destinationAddress; }
    public LocalDateTime getPlannedDepartureAt() { return plannedDepartureAt; }
    public void setPlannedDepartureAt(LocalDateTime plannedDepartureAt) { this.plannedDepartureAt = plannedDepartureAt; }
    public LocalDateTime getPlannedReturnAt() { return plannedReturnAt; }
    public void setPlannedReturnAt(LocalDateTime plannedReturnAt) { this.plannedReturnAt = plannedReturnAt; }
    public Long getVehicleCategoryId() { return vehicleCategoryId; }
    public void setVehicleCategoryId(Long vehicleCategoryId) { this.vehicleCategoryId = vehicleCategoryId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
