package com.bory.gad.dorm.base.dto;

import java.math.BigDecimal;

/**
 * 宿舍房间新增/修改请求。
 *
 * <p>current_occupancy 与 status 由系统维护：新增固定 0/AVAILABLE，修改不接收这两个字段；
 * 状态请通过状态变更接口流转。
 */
public class DormRoomUpsertRequest {

    private Long id;

    private Long companyId;

    private Long buildingId;

    private Long floorId;

    private String roomCode;

    private String roomName;

    private Long roomTypeId;

    private Long locationId;

    private String genderPolicy;

    private Integer capacity;

    private BigDecimal roomArea;

    private BigDecimal monthlyRent;

    private BigDecimal monthlyServiceFee;

    private String facilities;

    private Long managerEmployeeId;

    private String remark;

    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getBuildingId() { return buildingId; }
    public void setBuildingId(Long buildingId) { this.buildingId = buildingId; }
    public Long getFloorId() { return floorId; }
    public void setFloorId(Long floorId) { this.floorId = floorId; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public Long getRoomTypeId() { return roomTypeId; }
    public void setRoomTypeId(Long roomTypeId) { this.roomTypeId = roomTypeId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getGenderPolicy() { return genderPolicy; }
    public void setGenderPolicy(String genderPolicy) { this.genderPolicy = genderPolicy; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public BigDecimal getRoomArea() { return roomArea; }
    public void setRoomArea(BigDecimal roomArea) { this.roomArea = roomArea; }
    public BigDecimal getMonthlyRent() { return monthlyRent; }
    public void setMonthlyRent(BigDecimal monthlyRent) { this.monthlyRent = monthlyRent; }
    public BigDecimal getMonthlyServiceFee() { return monthlyServiceFee; }
    public void setMonthlyServiceFee(BigDecimal monthlyServiceFee) { this.monthlyServiceFee = monthlyServiceFee; }
    public String getFacilities() { return facilities; }
    public void setFacilities(String facilities) { this.facilities = facilities; }
    public Long getManagerEmployeeId() { return managerEmployeeId; }
    public void setManagerEmployeeId(Long managerEmployeeId) { this.managerEmployeeId = managerEmployeeId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
