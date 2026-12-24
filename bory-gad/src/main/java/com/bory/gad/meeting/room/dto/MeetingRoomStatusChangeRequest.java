package com.bory.gad.meeting.room.dto;

/** 会议室状态变更请求：room_status 与 open_status 可单独或同时变更，至少指定一项。 */
public class MeetingRoomStatusChangeRequest {

    private Integer versionNo;

    /** AVAILABLE/MAINTENANCE/SUSPENDED/CLOSED */
    private String roomStatus;

    /** OPEN/CLOSED */
    private String openStatus;

    private String reason;

    private String changeReason;

    private String sourceType;

    private Long sourceId;

    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getRoomStatus() { return roomStatus; }
    public void setRoomStatus(String roomStatus) { this.roomStatus = roomStatus; }
    public String getOpenStatus() { return openStatus; }
    public void setOpenStatus(String openStatus) { this.openStatus = openStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
}
