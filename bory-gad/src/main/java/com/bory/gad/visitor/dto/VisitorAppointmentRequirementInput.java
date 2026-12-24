package com.bory.gad.visitor.dto;

/**
 * 来访单接待要求入参。
 */
public class VisitorAppointmentRequirementInput {

    /** RECEPTION/MEETING/MEAL/PARKING/ACCESS/OTHER */
    private String requirementType;

    private String requirementDesc;

    /** 要求时间（可空，yyyy-MM-dd HH:mm:ss / yyyy-MM-dd） */
    private String requiredAt;

    private Long locationId;

    public String getRequirementType() { return requirementType; }
    public void setRequirementType(String requirementType) { this.requirementType = requirementType; }
    public String getRequirementDesc() { return requirementDesc; }
    public void setRequirementDesc(String requirementDesc) { this.requirementDesc = requirementDesc; }
    public String getRequiredAt() { return requiredAt; }
    public void setRequiredAt(String requiredAt) { this.requiredAt = requiredAt; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
}
