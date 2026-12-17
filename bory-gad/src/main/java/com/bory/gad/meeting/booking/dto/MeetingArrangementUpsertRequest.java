package com.bory.gad.meeting.booking.dto;

import java.util.List;

/** 会议安排新增/修改请求（gad_meeting_arrangement + gad_meeting_arrangement_room）。 */
public class MeetingArrangementUpsertRequest {

    private Long companyId;

    /** 安排单号由系统发号，手工传入将被拒绝 */
    private String arrangementNo;

    private Long applicationId;

    private Long bookingId;

    /** APPLICATION/BOOKING/ADJUSTMENT */
    private String arrangementType;

    private String remark;

    /** 安排会议室明细（新增/修改均必填非空） */
    private List<MeetingArrangementRoomRequest> rooms;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getArrangementNo() { return arrangementNo; }
    public void setArrangementNo(String arrangementNo) { this.arrangementNo = arrangementNo; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }
    public String getArrangementType() { return arrangementType; }
    public void setArrangementType(String arrangementType) { this.arrangementType = arrangementType; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<MeetingArrangementRoomRequest> getRooms() { return rooms; }
    public void setRooms(List<MeetingArrangementRoomRequest> rooms) { this.rooms = rooms; }
}
