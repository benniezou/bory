package com.bory.gad.vehicle.safety.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 叉车操作运行记录实体（gad_forklift_operation_record）。
 *
 * <p>状态机：IN_PROGRESS → COMPLETED / ABNORMAL / CANCELLED（均为终态）；
 * 每次登记运行前必须校验操作人员档案类型/状态/资格与有效叉车证。
 */
@TableName("gad_forklift_operation_record")
public class ForkliftOperationRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("operation_no")
    private String operationNo;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("operator_driver_id")
    private Long operatorDriverId;

    @TableField("task_id")
    private Long taskId;

    @TableField("operation_date")
    private LocalDate operationDate;

    @TableField("start_at")
    private LocalDateTime startAt;

    @TableField("end_at")
    private LocalDateTime endAt;

    @TableField("start_operating_hours")
    private BigDecimal startOperatingHours;

    @TableField("end_operating_hours")
    private BigDecimal endOperatingHours;

    @TableField("operating_hours_used")
    private BigDecimal operatingHoursUsed;

    @TableField("work_location_id")
    private Long workLocationId;

    @TableField("work_description")
    private String workDescription;

    @TableField("operation_status")
    private String operationStatus;

    @TableField("abnormal_flag")
    private Integer abnormalFlag;

    @TableField("abnormal_description")
    private String abnormalDescription;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getOperationNo() { return operationNo; }
    public void setOperationNo(String operationNo) { this.operationNo = operationNo; }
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
    public LocalDateTime getEndAt() { return endAt; }
    public void setEndAt(LocalDateTime endAt) { this.endAt = endAt; }
    public BigDecimal getStartOperatingHours() { return startOperatingHours; }
    public void setStartOperatingHours(BigDecimal startOperatingHours) { this.startOperatingHours = startOperatingHours; }
    public BigDecimal getEndOperatingHours() { return endOperatingHours; }
    public void setEndOperatingHours(BigDecimal endOperatingHours) { this.endOperatingHours = endOperatingHours; }
    public BigDecimal getOperatingHoursUsed() { return operatingHoursUsed; }
    public void setOperatingHoursUsed(BigDecimal operatingHoursUsed) { this.operatingHoursUsed = operatingHoursUsed; }
    public Long getWorkLocationId() { return workLocationId; }
    public void setWorkLocationId(Long workLocationId) { this.workLocationId = workLocationId; }
    public String getWorkDescription() { return workDescription; }
    public void setWorkDescription(String workDescription) { this.workDescription = workDescription; }
    public String getOperationStatus() { return operationStatus; }
    public void setOperationStatus(String operationStatus) { this.operationStatus = operationStatus; }
    public Integer getAbnormalFlag() { return abnormalFlag; }
    public void setAbnormalFlag(Integer abnormalFlag) { this.abnormalFlag = abnormalFlag; }
    public String getAbnormalDescription() { return abnormalDescription; }
    public void setAbnormalDescription(String abnormalDescription) { this.abnormalDescription = abnormalDescription; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
