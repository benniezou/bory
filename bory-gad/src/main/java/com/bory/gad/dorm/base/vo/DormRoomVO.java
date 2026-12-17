package com.bory.gad.dorm.base.vo;

/** 宿舍房间视图。 */
public class DormRoomVO {

    private String id;

    private String companyId;

    private String buildingId;

    private String floorId;

    private String roomCode;

    private String roomName;

    private String roomTypeId;

    private String locationId;

    private String genderPolicy;

    private Integer capacity;

    private Integer currentOccupancy;

    private String roomArea;

    private String monthlyRent;

    private String monthlyServiceFee;

    private String facilities;

    private String managerEmployeeId;

    private String status;

    private String remark;

    private String createdAt;

    private String updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getBuildingId() { return buildingId; }
    public void setBuildingId(String buildingId) { this.buildingId = buildingId; }
    public String getFloorId() { return floorId; }
    public void setFloorId(String floorId) { this.floorId = floorId; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public String getRoomTypeId() { return roomTypeId; }
    public void setRoomTypeId(String roomTypeId) { this.roomTypeId = roomTypeId; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getGenderPolicy() { return genderPolicy; }
    public void setGenderPolicy(String genderPolicy) { this.genderPolicy = genderPolicy; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public Integer getCurrentOccupancy() { return currentOccupancy; }
    public void setCurrentOccupancy(Integer currentOccupancy) { this.currentOccupancy = currentOccupancy; }
    public String getRoomArea() { return roomArea; }
    public void setRoomArea(String roomArea) { this.roomArea = roomArea; }
    public String getMonthlyRent() { return monthlyRent; }
    public void setMonthlyRent(String monthlyRent) { this.monthlyRent = monthlyRent; }
    public String getMonthlyServiceFee() { return monthlyServiceFee; }
    public void setMonthlyServiceFee(String monthlyServiceFee) { this.monthlyServiceFee = monthlyServiceFee; }
    public String getFacilities() { return facilities; }
    public void setFacilities(String facilities) { this.facilities = facilities; }
    public String getManagerEmployeeId() { return managerEmployeeId; }
    public void setManagerEmployeeId(String managerEmployeeId) { this.managerEmployeeId = managerEmployeeId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
