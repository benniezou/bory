package com.bory.gad.visitor.dto;

/** 统一来访管理：审核确认请求。 */
public class VisitorVisitDecisionRequest {

    private Integer version;

    /** APPROVED / REJECTED / RETURNED */
    private String decision;

    private String comment;

    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
