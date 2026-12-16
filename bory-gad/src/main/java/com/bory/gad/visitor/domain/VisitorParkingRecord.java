package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客停车记录（表 gad_visitor_parking_record，追加式明细，无 version/del_flag）。
 */
@TableName("gad_visitor_parking_record")
public class VisitorParkingRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_PARKED = "PARKED";

    public static final String STATUS_DEPARTED = "DEPARTED";

    public static final String STATUS_ABNORMAL = "ABNORMAL";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("visitor_vehicle_id")
    private Long visitorVehicleId;

    @TableField("parking_location_id")
    private Long parkingLocationId;

    @TableField("parking_space")
    private String parkingSpace;

    @TableField("parked_at")
    private LocalDateTime parkedAt;

    @TableField("departed_at")
    private LocalDateTime departedAt;

    @TableField("parking_status")
    private String parkingStatus;

    @TableField("recorded_by")
    private Long recordedBy;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getVisitorVehicleId() { return visitorVehicleId; }
    public void setVisitorVehicleId(Long visitorVehicleId) { this.visitorVehicleId = visitorVehicleId; }
    public Long getParkingLocationId() { return parkingLocationId; }
    public void setParkingLocationId(Long parkingLocationId) { this.parkingLocationId = parkingLocationId; }
    public String getParkingSpace() { return parkingSpace; }
    public void setParkingSpace(String parkingSpace) { this.parkingSpace = parkingSpace; }
    public LocalDateTime getParkedAt() { return parkedAt; }
    public void setParkedAt(LocalDateTime parkedAt) { this.parkedAt = parkedAt; }
    public LocalDateTime getDepartedAt() { return departedAt; }
    public void setDepartedAt(LocalDateTime departedAt) { this.departedAt = departedAt; }
    public String getParkingStatus() { return parkingStatus; }
    public void setParkingStatus(String parkingStatus) { this.parkingStatus = parkingStatus; }
    public Long getRecordedBy() { return recordedBy; }
    public void setRecordedBy(Long recordedBy) { this.recordedBy = recordedBy; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
