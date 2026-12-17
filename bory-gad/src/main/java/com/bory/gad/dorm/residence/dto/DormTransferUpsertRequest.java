package com.bory.gad.dorm.residence.dto;

import java.time.LocalDateTime;

public class DormTransferUpsertRequest {
    private Long companyId;
    private String transferNo;
    private Long allocationId;
    private Long employeeId;
    private Long sourceBuildingId;
    private Long sourceRoomId;
    private Long sourceBedId;
    private Long targetBuildingId;
    private Long targetRoomId;
    private Long targetBedId;
    private LocalDateTime plannedTransferAt;
    private String transferReason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTransferNo() { return transferNo; }
    public void setTransferNo(String transferNo) { this.transferNo = transferNo; }
    public Long getAllocationId() { return allocationId; }
    public void setAllocationId(Long allocationId) { this.allocationId = allocationId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getSourceBuildingId() { return sourceBuildingId; }
    public void setSourceBuildingId(Long sourceBuildingId) { this.sourceBuildingId = sourceBuildingId; }
    public Long getSourceRoomId() { return sourceRoomId; }
    public void setSourceRoomId(Long sourceRoomId) { this.sourceRoomId = sourceRoomId; }
    public Long getSourceBedId() { return sourceBedId; }
    public void setSourceBedId(Long sourceBedId) { this.sourceBedId = sourceBedId; }
    public Long getTargetBuildingId() { return targetBuildingId; }
    public void setTargetBuildingId(Long targetBuildingId) { this.targetBuildingId = targetBuildingId; }
    public Long getTargetRoomId() { return targetRoomId; }
    public void setTargetRoomId(Long targetRoomId) { this.targetRoomId = targetRoomId; }
    public Long getTargetBedId() { return targetBedId; }
    public void setTargetBedId(Long targetBedId) { this.targetBedId = targetBedId; }
    public LocalDateTime getPlannedTransferAt() { return plannedTransferAt; }
    public void setPlannedTransferAt(LocalDateTime plannedTransferAt) { this.plannedTransferAt = plannedTransferAt; }
    public String getTransferReason() { return transferReason; }
    public void setTransferReason(String transferReason) { this.transferReason = transferReason; }
}
