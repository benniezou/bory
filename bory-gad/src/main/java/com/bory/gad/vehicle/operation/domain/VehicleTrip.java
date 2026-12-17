package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 车辆行程（表 gad_vehicle_trip，GAD-08 批次3B）。
 *
 * <p>状态机：PREPARED（已准备）→ DEPARTED（已出发）→ RETURNED（已收车）→ COMPLETED（已完成）；
 * PREPARED → CANCELLED（已取消）。出车/收车同事务写 gad_vehicle_meter_record 并回写车辆里程/工时缓存；
 * 里程与运行小时只增不减（业务规则 09.5 #6）。
 */
@TableName("gad_vehicle_trip")
public class VehicleTrip implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("site_id")
    private Long siteId;

    @TableField("trip_no")
    private String tripNo;

    @TableField("dispatch_id")
    private Long dispatchId;

    @TableField("task_id")
    private Long taskId;

    @TableField("application_id")
    private Long applicationId;

    @TableField("vehicle_id")
    private Long vehicleId;

    @TableField("driver_id")
    private Long driverId;

    @TableField("trip_type")
    private String tripType;

    @TableField("trip_status")
    private String tripStatus;

    @TableField("planned_departure_at")
    private LocalDateTime plannedDepartureAt;

    @TableField("actual_departure_at")
    private LocalDateTime actualDepartureAt;

    @TableField("actual_return_at")
    private LocalDateTime actualReturnAt;

    @TableField("departure_location_id")
    private Long departureLocationId;

    @TableField("return_location_id")
    private Long returnLocationId;

    @TableField("departure_mileage")
    private BigDecimal departureMileage;

    @TableField("return_mileage")
    private BigDecimal returnMileage;

    @TableField("mileage_distance")
    private BigDecimal mileageDistance;

    @TableField("departure_operating_hours")
    private BigDecimal departureOperatingHours;

    @TableField("return_operating_hours")
    private BigDecimal returnOperatingHours;

    @TableField("operating_hours_used")
    private BigDecimal operatingHoursUsed;

    @TableField("departure_operator")
    private Long departureOperator;

    @TableField("return_operator")
    private Long returnOperator;

    @TableField("departure_remark")
    private String departureRemark;

    @TableField("return_remark")
    private String returnRemark;

    @TableField("abnormal_flag")
    private Integer abnormalFlag;

    @TableField("abnormal_description")
    private String abnormalDescription;

    @TableField("version")
    private Integer version;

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
    public String getTripNo() { return tripNo; }
    public void setTripNo(String tripNo) { this.tripNo = tripNo; }
    public Long getDispatchId() { return dispatchId; }
    public void setDispatchId(Long dispatchId) { this.dispatchId = dispatchId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }
    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }
    public String getTripType() { return tripType; }
    public void setTripType(String tripType) { this.tripType = tripType; }
    public String getTripStatus() { return tripStatus; }
    public void setTripStatus(String tripStatus) { this.tripStatus = tripStatus; }
    public LocalDateTime getPlannedDepartureAt() { return plannedDepartureAt; }
    public void setPlannedDepartureAt(LocalDateTime plannedDepartureAt) { this.plannedDepartureAt = plannedDepartureAt; }
    public LocalDateTime getActualDepartureAt() { return actualDepartureAt; }
    public void setActualDepartureAt(LocalDateTime actualDepartureAt) { this.actualDepartureAt = actualDepartureAt; }
    public LocalDateTime getActualReturnAt() { return actualReturnAt; }
    public void setActualReturnAt(LocalDateTime actualReturnAt) { this.actualReturnAt = actualReturnAt; }
    public Long getDepartureLocationId() { return departureLocationId; }
    public void setDepartureLocationId(Long departureLocationId) { this.departureLocationId = departureLocationId; }
    public Long getReturnLocationId() { return returnLocationId; }
    public void setReturnLocationId(Long returnLocationId) { this.returnLocationId = returnLocationId; }
    public BigDecimal getDepartureMileage() { return departureMileage; }
    public void setDepartureMileage(BigDecimal departureMileage) { this.departureMileage = departureMileage; }
    public BigDecimal getReturnMileage() { return returnMileage; }
    public void setReturnMileage(BigDecimal returnMileage) { this.returnMileage = returnMileage; }
    public BigDecimal getMileageDistance() { return mileageDistance; }
    public void setMileageDistance(BigDecimal mileageDistance) { this.mileageDistance = mileageDistance; }
    public BigDecimal getDepartureOperatingHours() { return departureOperatingHours; }
    public void setDepartureOperatingHours(BigDecimal departureOperatingHours) { this.departureOperatingHours = departureOperatingHours; }
    public BigDecimal getReturnOperatingHours() { return returnOperatingHours; }
    public void setReturnOperatingHours(BigDecimal returnOperatingHours) { this.returnOperatingHours = returnOperatingHours; }
    public BigDecimal getOperatingHoursUsed() { return operatingHoursUsed; }
    public void setOperatingHoursUsed(BigDecimal operatingHoursUsed) { this.operatingHoursUsed = operatingHoursUsed; }
    public Long getDepartureOperator() { return departureOperator; }
    public void setDepartureOperator(Long departureOperator) { this.departureOperator = departureOperator; }
    public Long getReturnOperator() { return returnOperator; }
    public void setReturnOperator(Long returnOperator) { this.returnOperator = returnOperator; }
    public String getDepartureRemark() { return departureRemark; }
    public void setDepartureRemark(String departureRemark) { this.departureRemark = departureRemark; }
    public String getReturnRemark() { return returnRemark; }
    public void setReturnRemark(String returnRemark) { this.returnRemark = returnRemark; }
    public Integer getAbnormalFlag() { return abnormalFlag; }
    public void setAbnormalFlag(Integer abnormalFlag) { this.abnormalFlag = abnormalFlag; }
    public String getAbnormalDescription() { return abnormalDescription; }
    public void setAbnormalDescription(String abnormalDescription) { this.abnormalDescription = abnormalDescription; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
