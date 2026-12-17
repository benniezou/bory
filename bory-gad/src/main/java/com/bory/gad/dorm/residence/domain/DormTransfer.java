package com.bory.gad.dorm.residence.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("gad_dormitory_transfer")
public class DormTransfer {
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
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
    private String status;
    private Long confirmedBy;
    private LocalDateTime confirmedAt;
    private String confirmResult;
    private String confirmComment;
    private LocalDateTime completedAt;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getConfirmResult() { return confirmResult; }
    public void setConfirmResult(String confirmResult) { this.confirmResult = confirmResult; }
    public String getConfirmComment() { return confirmComment; }
    public void setConfirmComment(String confirmComment) { this.confirmComment = confirmComment; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
