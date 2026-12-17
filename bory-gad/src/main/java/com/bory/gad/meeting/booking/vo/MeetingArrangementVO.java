package com.bory.gad.meeting.booking.vo;

import java.util.List;

/** 会议安排视图。 */
public class MeetingArrangementVO {

    private String id;

    private String companyId;

    private String arrangementNo;

    private String applicationId;

    private String bookingId;

    private String arrangementType;

    private String arrangedBy;

    private String arrangedAt;

    private String confirmStatus;

    private String confirmedBy;

    private String confirmedAt;

    private String remark;

    private String createdAt;

    /** 安排会议室明细（仅详情返回） */
    private List<MeetingArrangementRoomVO> rooms;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getArrangementNo() { return arrangementNo; }
    public void setArrangementNo(String arrangementNo) { this.arrangementNo = arrangementNo; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public String getBookingId() { return bookingId; }
    public void setBookingId(String bookingId) { this.bookingId = bookingId; }
    public String getArrangementType() { return arrangementType; }
    public void setArrangementType(String arrangementType) { this.arrangementType = arrangementType; }
    public String getArrangedBy() { return arrangedBy; }
    public void setArrangedBy(String arrangedBy) { this.arrangedBy = arrangedBy; }
    public String getArrangedAt() { return arrangedAt; }
    public void setArrangedAt(String arrangedAt) { this.arrangedAt = arrangedAt; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public String getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(String confirmedBy) { this.confirmedBy = confirmedBy; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public List<MeetingArrangementRoomVO> getRooms() { return rooms; }
    public void setRooms(List<MeetingArrangementRoomVO> rooms) { this.rooms = rooms; }
}
