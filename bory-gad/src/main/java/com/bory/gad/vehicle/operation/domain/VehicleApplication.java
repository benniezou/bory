package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 公务用车申请（表 gad_vehicle_application，GAD-08 批次3B）。
 *
 * <p>状态机：DRAFT（草稿）→ SUBMITTED（已提交）→ UNDER_REVIEW（审核中）/ APPROVED（已通过）/
 * REJECTED（已驳回）/ DRAFT（退回修改）；SUBMITTED/UNDER_REVIEW → WITHDRAWN（已撤回）；
 * DRAFT/SUBMITTED/UNDER_REVIEW/APPROVED → CANCELLED（已取消）；
 * APPROVED → DISPATCHED（已派车）→ COMPLETED（已完成）。同公司下 application_no 唯一。
 */
@TableName("gad_vehicle_application")
public class VehicleApplication implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("application_no")
    private String applicationNo;

    @TableField("applicant_id")
    private Long applicantId;

    @TableField("applicant_name")
    private String applicantName;

    @TableField("department_id")
    private Long departmentId;

    @TableField("department_name")
    private String departmentName;

    @TableField("contact_mobile")
    private String contactMobile;

    @TableField("application_type")
    private String applicationType;

    @TableField("travel_purpose")
    private String travelPurpose;

    @TableField("passenger_count")
    private Integer passengerCount;

    @TableField("departure_location_id")
    private Long departureLocationId;

    @TableField("departure_address")
    private String departureAddress;

    @TableField("destination_location_id")
    private Long destinationLocationId;

    @TableField("destination_address")
    private String destinationAddress;

    @TableField("planned_departure_at")
    private LocalDateTime plannedDepartureAt;

    @TableField("planned_return_at")
    private LocalDateTime plannedReturnAt;

    @TableField("vehicle_category_id")
    private Long vehicleCategoryId;

    @TableField("assigned_vehicle_id")
    private Long assignedVehicleId;

    @TableField("assigned_driver_id")
    private Long assignedDriverId;

    @TableField("application_status")
    private String applicationStatus;

    @TableField("review_level")
    private Integer reviewLevel;

    @TableField("review_result")
    private String reviewResult;

    @TableField("review_comment")
    private String reviewComment;

    @TableField("reviewed_by")
    private Long reviewedBy;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("remark")
    private String remark;

    @TableField("version")
    private Integer version;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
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
    public Long getAssignedVehicleId() { return assignedVehicleId; }
    public void setAssignedVehicleId(Long assignedVehicleId) { this.assignedVehicleId = assignedVehicleId; }
    public Long getAssignedDriverId() { return assignedDriverId; }
    public void setAssignedDriverId(Long assignedDriverId) { this.assignedDriverId = assignedDriverId; }
    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public Integer getReviewLevel() { return reviewLevel; }
    public void setReviewLevel(Integer reviewLevel) { this.reviewLevel = reviewLevel; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public Long getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Long reviewedBy) { this.reviewedBy = reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
