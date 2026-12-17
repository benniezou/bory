package com.bory.gad.vehicle.operation.dto;

/** 用车申请审核请求（APPROVED / REJECTED / RETURNED）。 */
public class VehicleApplicationReviewRequest {

    private String reviewResult;

    private String reviewComment;

    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
}
