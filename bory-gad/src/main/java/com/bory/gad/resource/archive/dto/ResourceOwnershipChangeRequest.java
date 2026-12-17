package com.bory.gad.resource.archive.dto;

import java.time.LocalDateTime;

/** 资源归属及责任关系变更请求（gad_resource_ownership）。 */
public class ResourceOwnershipChangeRequest {

    /** MANAGEMENT/USAGE，默认 MANAGEMENT */
    private String relationType;

    /** COMPANY/DEPARTMENT/PERSON/PUBLIC_AREA/UNASSIGNED */
    private String ownerType;

    private Long ownerId;

    private Long deptId;

    private Long employeeId;

    private Long locationId;

    private String changeReason;

    private String reason;

    private LocalDateTime validFrom;

    private String sourceType;

    private Long sourceId;

    public String getRelationType() { return relationType; }
    public void setRelationType(String relationType) { this.relationType = relationType; }
    public String getOwnerType() { return ownerType; }
    public void setOwnerType(String ownerType) { this.ownerType = ownerType; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getEmployeeId() { return employeeId; }
    public void setEmployeeId(Long employeeId) { this.employeeId = employeeId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDateTime validFrom) { this.validFrom = validFrom; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceId() { return sourceId; }
    public void setSourceId(Long sourceId) { this.sourceId = sourceId; }
}
