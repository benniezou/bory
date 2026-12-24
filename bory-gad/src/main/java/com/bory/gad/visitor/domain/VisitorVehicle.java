package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客来访车辆登记（表 gad_visitor_vehicle，GAD-05 05.9；不替代 GAD-08 企业车辆档案）。
 *
 * <p>状态机：REGISTERED → ENTERED → PARKED → EXITED（异常可标 ABNORMAL）。
 * record_source：MANUAL（GAD-05 代录进出时刻）/ GATE_SYSTEM（有道闸时不在本模块重复存）。
 */
@TableName("gad_visitor_vehicle")
public class VisitorVehicle implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_REGISTERED = "REGISTERED";

    public static final String STATUS_ENTERED = "ENTERED";

    public static final String STATUS_PARKED = "PARKED";

    public static final String STATUS_EXITED = "EXITED";

    public static final String STATUS_ABNORMAL = "ABNORMAL";

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String SOURCE_GATE_SYSTEM = "GATE_SYSTEM";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;


    @TableField("appointment_id")
    private Long appointmentId;

    @TableField("checkin_id")
    private Long checkinId;

    @TableField("vehicle_plate")
    private String vehiclePlate;

    @TableField("vehicle_type")
    private String vehicleType;

    @TableField("vehicle_brand")
    private String vehicleBrand;

    @TableField("vehicle_color")
    private String vehicleColor;

    @TableField("driver_name")
    private String driverName;

    @TableField("driver_mobile")
    private String driverMobile;

    @TableField("parking_required")
    private Integer parkingRequired;

    @TableField("parking_location_id")
    private Long parkingLocationId;

    @TableField("parking_space")
    private String parkingSpace;

    @TableField("entry_at")
    private LocalDateTime entryAt;

    @TableField("exit_at")
    private LocalDateTime exitAt;

    @TableField("record_source")
    private String recordSource;

    @TableField("vehicle_status")
    private String vehicleStatus;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_by")
    private Long updatedBy;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    @Version
    @TableField("version_no")
    private Integer versionNo;

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAppointmentId() { return appointmentId; }
    public void setAppointmentId(Long appointmentId) { this.appointmentId = appointmentId; }
    public Long getCheckinId() { return checkinId; }
    public void setCheckinId(Long checkinId) { this.checkinId = checkinId; }
    public String getVehiclePlate() { return vehiclePlate; }
    public void setVehiclePlate(String vehiclePlate) { this.vehiclePlate = vehiclePlate; }
    public String getVehicleType() { return vehicleType; }
    public void setVehicleType(String vehicleType) { this.vehicleType = vehicleType; }
    public String getVehicleBrand() { return vehicleBrand; }
    public void setVehicleBrand(String vehicleBrand) { this.vehicleBrand = vehicleBrand; }
    public String getVehicleColor() { return vehicleColor; }
    public void setVehicleColor(String vehicleColor) { this.vehicleColor = vehicleColor; }
    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }
    public String getDriverMobile() { return driverMobile; }
    public void setDriverMobile(String driverMobile) { this.driverMobile = driverMobile; }
    public Integer getParkingRequired() { return parkingRequired; }
    public void setParkingRequired(Integer parkingRequired) { this.parkingRequired = parkingRequired; }
    public Long getParkingLocationId() { return parkingLocationId; }
    public void setParkingLocationId(Long parkingLocationId) { this.parkingLocationId = parkingLocationId; }
    public String getParkingSpace() { return parkingSpace; }
    public void setParkingSpace(String parkingSpace) { this.parkingSpace = parkingSpace; }
    public LocalDateTime getEntryAt() { return entryAt; }
    public void setEntryAt(LocalDateTime entryAt) { this.entryAt = entryAt; }
    public LocalDateTime getExitAt() { return exitAt; }
    public void setExitAt(LocalDateTime exitAt) { this.exitAt = exitAt; }
    public String getRecordSource() { return recordSource; }
    public void setRecordSource(String recordSource) { this.recordSource = recordSource; }
    public String getVehicleStatus() { return vehicleStatus; }
    public void setVehicleStatus(String vehicleStatus) { this.vehicleStatus = vehicleStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
