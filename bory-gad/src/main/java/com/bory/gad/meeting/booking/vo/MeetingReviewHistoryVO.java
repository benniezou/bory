package com.bory.gad.meeting.booking.vo;

/** 会议人工审核历史视图。 */
public class MeetingReviewHistoryVO {

    private String id;

    private String companyId;

    private String businessType;

    private String businessId;

    private Integer reviewSequence;

    private String reviewResult;

    private String reviewerId;

    private String reviewComment;

    private String reviewedAt;

    private String attachmentRelationId;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public String getBusinessId() { return businessId; }
    public void setBusinessId(String businessId) { this.businessId = businessId; }
    public Integer getReviewSequence() { return reviewSequence; }
    public void setReviewSequence(Integer reviewSequence) { this.reviewSequence = reviewSequence; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getAttachmentRelationId() { return attachmentRelationId; }
    public void setAttachmentRelationId(String attachmentRelationId) { this.attachmentRelationId = attachmentRelationId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
