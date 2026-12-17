package com.bory.gad.resource.archive.dto;

import java.time.LocalDateTime;

/** 资源地点变更请求（gad_resource_location_history）。 */
public class ResourceLocationChangeRequest {

    /** STORAGE/USAGE/RESPONSIBILITY */
    private String locationRole;

    private Long afterLocationId;

    private String changeReason;

    private String reason;

    private Long confirmerId;

    private LocalDateTime effectiveAt;

    public String getLocationRole() { return locationRole; }
    public void setLocationRole(String locationRole) { this.locationRole = locationRole; }
    public Long getAfterLocationId() { return afterLocationId; }
    public void setAfterLocationId(Long afterLocationId) { this.afterLocationId = afterLocationId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public Long getConfirmerId() { return confirmerId; }
    public void setConfirmerId(Long confirmerId) { this.confirmerId = confirmerId; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
}
