package com.bory.gad.meeting.booking.dto;

/** 会议人工审核历史查询条件（业务类型 + 业务ID，只读）。 */
public class MeetingReviewHistoryQuery {


    /** APPLICATION/BOOKING/ARRANGEMENT */
    private String businessType;

    private Long businessId;

    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
}
