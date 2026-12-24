package com.bory.gad.visitor.vo;

/** 访客限制名单复核历史出参（05.11）。 */
public class VisitorRestrictionReviewVO {

    private String id;

    private String restrictionId;

    private String reviewAction;

    private String reviewResult;

    private String reviewerId;

    private String reviewReason;

    private String reviewedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getRestrictionId() { return restrictionId; }
    public void setRestrictionId(String restrictionId) { this.restrictionId = restrictionId; }
    public String getReviewAction() { return reviewAction; }
    public void setReviewAction(String reviewAction) { this.reviewAction = reviewAction; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewReason() { return reviewReason; }
    public void setReviewReason(String reviewReason) { this.reviewReason = reviewReason; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
}
