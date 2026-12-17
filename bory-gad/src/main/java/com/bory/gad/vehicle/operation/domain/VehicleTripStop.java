package com.bory.gad.vehicle.operation.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 车辆行程停靠点（表 gad_vehicle_trip_stop，GAD-08 批次3B）。
 *
 * <p>按 trip_id + stop_sequence 排序；停靠点整体替换（先删后插）与行程状态 CAS 在同一事务内完成。
 * 注意：该表无 company_id 列，公司归属通过 trip_id 关联 gad_vehicle_trip 判定。
 */
@TableName("gad_vehicle_trip_stop")
public class VehicleTripStop implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("trip_id")
    private Long tripId;

    @TableField("stop_sequence")
    private Integer stopSequence;

    @TableField("stop_type")
    private String stopType;

    @TableField("location_id")
    private Long locationId;

    @TableField("address_snapshot")
    private String addressSnapshot;

    @TableField("planned_arrival_at")
    private LocalDateTime plannedArrivalAt;

    @TableField("actual_arrival_at")
    private LocalDateTime actualArrivalAt;

    @TableField("planned_departure_at")
    private LocalDateTime plannedDepartureAt;

    @TableField("actual_departure_at")
    private LocalDateTime actualDepartureAt;

    @TableField("stop_description")
    private String stopDescription;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public Integer getStopSequence() { return stopSequence; }
    public void setStopSequence(Integer stopSequence) { this.stopSequence = stopSequence; }
    public String getStopType() { return stopType; }
    public void setStopType(String stopType) { this.stopType = stopType; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getAddressSnapshot() { return addressSnapshot; }
    public void setAddressSnapshot(String addressSnapshot) { this.addressSnapshot = addressSnapshot; }
    public LocalDateTime getPlannedArrivalAt() { return plannedArrivalAt; }
    public void setPlannedArrivalAt(LocalDateTime plannedArrivalAt) { this.plannedArrivalAt = plannedArrivalAt; }
    public LocalDateTime getActualArrivalAt() { return actualArrivalAt; }
    public void setActualArrivalAt(LocalDateTime actualArrivalAt) { this.actualArrivalAt = actualArrivalAt; }
    public LocalDateTime getPlannedDepartureAt() { return plannedDepartureAt; }
    public void setPlannedDepartureAt(LocalDateTime plannedDepartureAt) { this.plannedDepartureAt = plannedDepartureAt; }
    public LocalDateTime getActualDepartureAt() { return actualDepartureAt; }
    public void setActualDepartureAt(LocalDateTime actualDepartureAt) { this.actualDepartureAt = actualDepartureAt; }
    public String getStopDescription() { return stopDescription; }
    public void setStopDescription(String stopDescription) { this.stopDescription = stopDescription; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
