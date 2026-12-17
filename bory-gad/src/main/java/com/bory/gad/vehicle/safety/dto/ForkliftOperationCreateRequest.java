package com.bory.gad.vehicle.safety.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 叉车操作运行记录登记请求。 */
public class ForkliftOperationCreateRequest {

    private Long companyId;

    private Long siteId;

    private Long vehicleId;

    private Long operatorDriverId;

    private Long taskId;

    private LocalDate operationDate;

    private LocalDateTime startAt;

    private BigDecimal startOperatingHours;

    private Long workLocationId;

    private String workDescription;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getOperatorDriverId() { return operatorDriverId; }
    public void setOperatorDriverId(Long operatorDriverId) { this.operatorDriverId = operatorDriverId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public LocalDate getOperationDate() { return operationDate; }
    public void setOperationDate(LocalDate operationDate) { this.operationDate = operationDate; }
    public LocalDateTime getStartAt() { return startAt; }
    public void setStartAt(LocalDateTime startAt) { this.startAt = startAt; }
    public BigDecimal getStartOperatingHours() { return startOperatingHours; }
    public void setStartOperatingHours(BigDecimal startOperatingHours) { this.startOperatingHours = startOperatingHours; }
    public Long getWorkLocationId() { return workLocationId; }
    public void setWorkLocationId(Long workLocationId) { this.workLocationId = workLocationId; }
    public String getWorkDescription() { return workDescription; }
    public void setWorkDescription(String workDescription) { this.workDescription = workDescription; }
}
