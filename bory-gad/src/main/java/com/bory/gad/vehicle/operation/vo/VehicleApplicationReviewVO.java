package com.bory.gad.vehicle.operation.vo;

/** 用车申请审核记录出参。 */
public class VehicleApplicationReviewVO {

    private String id;

    private String companyId;

    private String applicationId;

    private Integer reviewLevel;

    private String reviewerId;

    private String reviewerName;

    private String reviewResult;

    private String reviewComment;

    private String reviewedAt;

    private String reviewSnapshot;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getApplicationId() { return applicationId; }
    public void setApplicationId(String applicationId) { this.applicationId = applicationId; }
    public Integer getReviewLevel() { return reviewLevel; }
    public void setReviewLevel(Integer reviewLevel) { this.reviewLevel = reviewLevel; }
    public String getReviewerId() { return reviewerId; }
    public void setReviewerId(String reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewerName() { return reviewerName; }
    public void setReviewerName(String reviewerName) { this.reviewerName = reviewerName; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public String getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(String reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewSnapshot() { return reviewSnapshot; }
    public void setReviewSnapshot(String reviewSnapshot) { this.reviewSnapshot = reviewSnapshot; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
