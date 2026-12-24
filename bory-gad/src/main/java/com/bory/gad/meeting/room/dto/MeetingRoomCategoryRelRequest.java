package com.bory.gad.meeting.room.dto;

/** 会议室分类绑定请求。 */
public class MeetingRoomCategoryRelRequest {


    private Long roomId;

    private Long categoryId;

    public Long getRoomId() { return roomId; }
    public void setRoomId(Long roomId) { this.roomId = roomId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
}
