package com.bory.gad.resource.archive.dto;

/** 转换单审核/取消动作请求。 */
public class ResourceConversionActionRequest {

    /** 审核是否通过（可选；与 decision 二选一） */
    private Boolean approved;

    /** APPROVE/REJECT（可选） */
    private String decision;

    private String reviewOpinion;

    private String changeReason;

    private String reason;

    public Boolean getApproved() { return approved; }
    public void setApproved(Boolean approved) { this.approved = approved; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getReviewOpinion() { return reviewOpinion; }
    public void setReviewOpinion(String reviewOpinion) { this.reviewOpinion = reviewOpinion; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
