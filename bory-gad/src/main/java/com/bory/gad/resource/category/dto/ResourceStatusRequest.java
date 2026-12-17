package com.bory.gad.resource.category.dto;

/** 资源分类配置通用状态变更请求。 */
public class ResourceStatusRequest {

    private String targetStatus;

    private String status;

    private String changeReason;

    private String reason;

    /** 影响范围分析快照（JSON，可选） */
    private String impactSnapshot;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getImpactSnapshot() { return impactSnapshot; }
    public void setImpactSnapshot(String impactSnapshot) { this.impactSnapshot = impactSnapshot; }
}
