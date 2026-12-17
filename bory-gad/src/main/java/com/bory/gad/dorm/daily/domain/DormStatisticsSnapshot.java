package com.bory.gad.dorm.daily.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * GAD 宿舍统计快照（gad_dormitory_statistics_snapshot）。
 */
@TableName("gad_dormitory_statistics_snapshot")
public class DormStatisticsSnapshot implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("snapshot_date")
    private LocalDate snapshotDate;

    @TableField("building_id")
    private Long buildingId;

    @TableField("room_total")
    private Integer roomTotal;

    @TableField("bed_total")
    private Integer bedTotal;

    @TableField("bed_occupied")
    private Integer bedOccupied;

    @TableField("bed_reserved")
    private Integer bedReserved;

    @TableField("bed_available")
    private Integer bedAvailable;

    @TableField("bed_maintenance")
    private Integer bedMaintenance;

    @TableField("employee_count")
    private Integer employeeCount;

    @TableField("occupancy_rate")
    private BigDecimal occupancyRate;

    @TableField("monthly_fee_amount")
    private BigDecimal monthlyFeeAmount;

    @TableField("outstanding_amount")
    private BigDecimal outstandingAmount;

    @TableField("exception_count")
    private Integer exceptionCount;

    @TableField("generated_at")
    private LocalDateTime generatedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Integer getRoomTotal() { return roomTotal; }
    public void setRoomTotal(Integer roomTotal) { this.roomTotal = roomTotal; }
    public Integer getBedTotal() { return bedTotal; }
    public void setBedTotal(Integer bedTotal) { this.bedTotal = bedTotal; }
    public Integer getBedOccupied() { return bedOccupied; }
    public void setBedOccupied(Integer bedOccupied) { this.bedOccupied = bedOccupied; }
    public Integer getBedReserved() { return bedReserved; }
    public void setBedReserved(Integer bedReserved) { this.bedReserved = bedReserved; }
    public Integer getBedAvailable() { return bedAvailable; }
    public void setBedAvailable(Integer bedAvailable) { this.bedAvailable = bedAvailable; }
    public Integer getBedMaintenance() { return bedMaintenance; }
    public void setBedMaintenance(Integer bedMaintenance) { this.bedMaintenance = bedMaintenance; }
    public Integer getEmployeeCount() { return employeeCount; }
    public void setEmployeeCount(Integer employeeCount) { this.employeeCount = employeeCount; }
    public BigDecimal getOccupancyRate() { return occupancyRate; }
    public void setOccupancyRate(BigDecimal occupancyRate) { this.occupancyRate = occupancyRate; }
    public BigDecimal getMonthlyFeeAmount() { return monthlyFeeAmount; }
    public void setMonthlyFeeAmount(BigDecimal monthlyFeeAmount) { this.monthlyFeeAmount = monthlyFeeAmount; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public Integer getExceptionCount() { return exceptionCount; }
    public void setExceptionCount(Integer exceptionCount) { this.exceptionCount = exceptionCount; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(LocalDateTime generatedAt) { this.generatedAt = generatedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
