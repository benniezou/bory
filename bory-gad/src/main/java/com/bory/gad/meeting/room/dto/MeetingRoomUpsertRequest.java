package com.bory.gad.meeting.room.dto;

import java.math.BigDecimal;

/** 会议室档案新增/修改请求。修改必须提供 changeReason。 */
public class MeetingRoomUpsertRequest {

    private Long id;

    private Long companyId;

    /** 可选：请求携带时校验当前版本，避免覆盖他人修改。 */
    private Integer versionNo;

    /** 会议室编码由系统发放，不允许手工指定。 */
    private String roomCode;

    private String roomName;

    /** STANDARD/TRAINING/BOARDROOM/VIDEO/MULTIFUNCTION/OTHER */
    private String roomType;

    private Long locationId;

    private String buildingName;

    private String floorName;

    private BigDecimal roomArea;

    private Integer capacity;

    private Integer maxCapacity;

    /** THEATER/CLASSROOM/U_SHAPE/BOARDROOM/ROUND/OTHER */
    private String layoutType;

    private Long managerDeptId;

    private Long managerEmployeeId;

    private String description;

    /** 修改必填；新增默认「创建会议室」。 */
    private String changeReason;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getRoomCode() { return roomCode; }
    public void setRoomCode(String roomCode) { this.roomCode = roomCode; }
    public String getRoomName() { return roomName; }
    public void setRoomName(String roomName) { this.roomName = roomName; }
    public String getRoomType() { return roomType; }
    public void setRoomType(String roomType) { this.roomType = roomType; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getBuildingName() { return buildingName; }
    public void setBuildingName(String buildingName) { this.buildingName = buildingName; }
    public String getFloorName() { return floorName; }
    public void setFloorName(String floorName) { this.floorName = floorName; }
    public BigDecimal getRoomArea() { return roomArea; }
    public void setRoomArea(BigDecimal roomArea) { this.roomArea = roomArea; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public Integer getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }
    public String getLayoutType() { return layoutType; }
    public void setLayoutType(String layoutType) { this.layoutType = layoutType; }
    public Long getManagerDeptId() { return managerDeptId; }
    public void setManagerDeptId(Long managerDeptId) { this.managerDeptId = managerDeptId; }
    public Long getManagerEmployeeId() { return managerEmployeeId; }
    public void setManagerEmployeeId(Long managerEmployeeId) { this.managerEmployeeId = managerEmployeeId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
}
