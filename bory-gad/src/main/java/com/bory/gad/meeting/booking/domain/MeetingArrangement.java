package com.bory.gad.meeting.booking.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议安排主记录（gad_meeting_arrangement）。
 */
@TableName("gad_meeting_arrangement")
public class MeetingArrangement implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("arrangement_no")
    private String arrangementNo;

    @TableField("application_id")
    private Long applicationId;

    @TableField("booking_id")
    private Long bookingId;

    /** APPLICATION/BOOKING/ADJUSTMENT */
    @TableField("arrangement_type")
    private String arrangementType;

    @TableField("arranged_by")
    private Long arrangedBy;

    @TableField("arranged_at")
    private LocalDateTime arrangedAt;

    /** PENDING/CONFIRMED/REJECTED */
    @TableField("confirm_status")
    private String confirmStatus;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Long getArrangedBy() { return arrangedBy; }
    public void setArrangedBy(Long arrangedBy) { this.arrangedBy = arrangedBy; }
    public LocalDateTime getArrangedAt() { return arrangedAt; }
    public void setArrangedAt(LocalDateTime arrangedAt) { this.arrangedAt = arrangedAt; }
    public String getConfirmStatus() { return confirmStatus; }
    public void setConfirmStatus(String confirmStatus) { this.confirmStatus = confirmStatus; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
