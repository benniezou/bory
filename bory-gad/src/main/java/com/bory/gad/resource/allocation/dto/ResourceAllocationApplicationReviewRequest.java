package com.bory.gad.resource.allocation.dto;

import java.util.List;

/** 办公资源分配申请审核请求。 */
public class ResourceAllocationApplicationReviewRequest {

    /** APPROVED/REJECTED/RETURNED */
    private String reviewResult;

    private String reviewComment;

    /** 审核通过时允许按明细调整批准数量（可选） */
    private List<ResourceAllocationApplicationLineDecision> lineDecisions;

    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public List<ResourceAllocationApplicationLineDecision> getLineDecisions() { return lineDecisions; }
    public void setLineDecisions(List<ResourceAllocationApplicationLineDecision> lineDecisions) { this.lineDecisions = lineDecisions; }
}
