package com.bory.gad.vehicle.safety.vo;

/** 叉车操作运行记录视图。 */
public class ForkliftOperationVO {

    private String id;

    private String companyId;

    private String siteId;

    private String operationNo;

    private String vehicleId;

    private String operatorDriverId;

    private String taskId;

    private String operationDate;

    private String startAt;

    private String endAt;

    private String startOperatingHours;

    private String endOperatingHours;

    private String operatingHoursUsed;

    private String workLocationId;

    private String workDescription;

    private String operationStatus;

    private Integer abnormalFlag;

    private String abnormalDescription;

    private String recordedBy;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getSiteId() { return siteId; }
    public void setSiteId(String siteId) { this.siteId = siteId; }
    public String getOperationNo() { return operationNo; }
    public void setOperationNo(String operationNo) { this.operationNo = operationNo; }
    public String getVehicleId() { return vehicleId; }
    public void setVehicleId(String vehicleId) { this.vehicleId = vehicleId; }
    public String getOperatorDriverId() { return operatorDriverId; }
    public void setOperatorDriverId(String operatorDriverId) { this.operatorDriverId = operatorDriverId; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getOperationDate() { return operationDate; }
    public void setOperationDate(String operationDate) { this.operationDate = operationDate; }
    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }
    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }
    public String getStartOperatingHours() { return startOperatingHours; }
    public void setStartOperatingHours(String startOperatingHours) { this.startOperatingHours = startOperatingHours; }
    public String getEndOperatingHours() { return endOperatingHours; }
    public void setEndOperatingHours(String endOperatingHours) { this.endOperatingHours = endOperatingHours; }
    public String getOperatingHoursUsed() { return operatingHoursUsed; }
    public void setOperatingHoursUsed(String operatingHoursUsed) { this.operatingHoursUsed = operatingHoursUsed; }
    public String getWorkLocationId() { return workLocationId; }
    public void setWorkLocationId(String workLocationId) { this.workLocationId = workLocationId; }
    public String getWorkDescription() { return workDescription; }
    public void setWorkDescription(String workDescription) { this.workDescription = workDescription; }
    public String getOperationStatus() { return operationStatus; }
    public void setOperationStatus(String operationStatus) { this.operationStatus = operationStatus; }
    public Integer getAbnormalFlag() { return abnormalFlag; }
    public void setAbnormalFlag(Integer abnormalFlag) { this.abnormalFlag = abnormalFlag; }
    public String getAbnormalDescription() { return abnormalDescription; }
    public void setAbnormalDescription(String abnormalDescription) { this.abnormalDescription = abnormalDescription; }
    public String getRecordedBy() { return recordedBy; }
    public void setRecordedBy(String recordedBy) { this.recordedBy = recordedBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
