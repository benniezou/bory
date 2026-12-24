package com.bory.gad.meeting.booking.dto;

/** 会议申请审核请求。 */
public class MeetingApplicationReviewRequest {

    /** APPROVED/REJECTED/RETURNED */
    private String reviewResult;

    private String reviewComment;

    /** 审核附件关系ID（sys_file_relation），可空 */
    private Long attachmentRelationId;

    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public Long getAttachmentRelationId() { return attachmentRelationId; }
    public void setAttachmentRelationId(Long attachmentRelationId) { this.attachmentRelationId = attachmentRelationId; }
}
