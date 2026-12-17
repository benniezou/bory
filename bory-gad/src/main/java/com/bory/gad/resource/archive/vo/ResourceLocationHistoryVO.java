package com.bory.gad.resource.archive.vo;

/** 资源地点历史视图。 */
public class ResourceLocationHistoryVO {

    private String id;

    private String companyId;

    private String resourceId;

    private String locationRole;

    private String beforeLocationId;

    private String afterLocationId;

    private String changeReason;

    private String operatorId;

    private String confirmerId;

    private String confirmedAt;

    private String effectiveAt;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getLocationRole() { return locationRole; }
    public void setLocationRole(String locationRole) { this.locationRole = locationRole; }
    public String getBeforeLocationId() { return beforeLocationId; }
    public void setBeforeLocationId(String beforeLocationId) { this.beforeLocationId = beforeLocationId; }
    public String getAfterLocationId() { return afterLocationId; }
    public void setAfterLocationId(String afterLocationId) { this.afterLocationId = afterLocationId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getConfirmerId() { return confirmerId; }
    public void setConfirmerId(String confirmerId) { this.confirmerId = confirmerId; }
    public String getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(String confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(String effectiveAt) { this.effectiveAt = effectiveAt; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
