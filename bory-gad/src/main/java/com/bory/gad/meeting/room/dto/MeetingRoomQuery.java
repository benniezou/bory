package com.bory.gad.meeting.room.dto;

/** 会议室档案分页查询条件。 */
public class MeetingRoomQuery {

    private Long companyId;

    private String roomType;

    private String openStatus;

    private String roomStatus;

    private Long locationId;

    private String keyword;

    private long pageNum;

    private long pageSize;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getRoomType() { return roomType; }
    public void setRoomType(String roomType) { this.roomType = roomType; }
    public String getOpenStatus() { return openStatus; }
    public void setOpenStatus(String openStatus) { this.openStatus = openStatus; }
    public String getRoomStatus() { return roomStatus; }
    public void setRoomStatus(String roomStatus) { this.roomStatus = roomStatus; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
