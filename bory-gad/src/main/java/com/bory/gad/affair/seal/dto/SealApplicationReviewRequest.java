package com.bory.gad.affair.seal.dto;

/** 用印申请审核请求。 */
public class SealApplicationReviewRequest {

    /** APPROVED/REJECTED/RETURNED */
    private String decision;

    /** 审核意见：驳回/退回必填 */
    private String comment;

    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
