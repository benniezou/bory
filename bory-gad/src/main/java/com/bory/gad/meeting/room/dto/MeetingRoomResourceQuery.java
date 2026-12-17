package com.bory.gad.meeting.room.dto;

/** 会议室办公资源配置分页查询条件。 */
public class MeetingRoomResourceQuery {

    private Long companyId;

    private Long roomId;

    private Long resourceId;

    private String resourceRole;

    private String status;

    private String keyword;

    private long pageNum;

    private long pageSize;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long resourceId) { this.resourceId = resourceId; }
    public String getResourceRole() { return resourceRole; }
    public void setResourceRole(String resourceRole) { this.resourceRole = resourceRole; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public long getPageNum() { return pageNum; }
    public void setPageNum(long pageNum) { this.pageNum = pageNum; }
    public long getPageSize() { return pageSize; }
    public void setPageSize(long pageSize) { this.pageSize = pageSize; }
}
