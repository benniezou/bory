package com.bory.gad.visitor.dto;

/** 访客档案合并入参。 */
public class VisitorMergeRequest {

    private Long targetVisitorId;

    private String mergeReason;

    public Long getTargetVisitorId() { return targetVisitorId; }
    public void setTargetVisitorId(Long targetVisitorId) { this.targetVisitorId = targetVisitorId; }
    public String getMergeReason() { return mergeReason; }
    public void setMergeReason(String mergeReason) { this.mergeReason = mergeReason; }
}
