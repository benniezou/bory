package com.bory.gad.visitor.vo;

/**
 * 来访单接待要求出参。
 */
public class VisitorAppointmentRequirementVO {

    private String id;

    private String appointmentId;

    private String requirementType;

    private String requirementDesc;

    private String requiredAt;

    private String locationId;

    private String status;

    private String assignedTo;

    private String resultNote;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAppointmentId() { return appointmentId; }
    public void setAppointmentId(String appointmentId) { this.appointmentId = appointmentId; }
    public String getRequirementType() { return requirementType; }
    public void setRequirementType(String requirementType) { this.requirementType = requirementType; }
    public String getRequirementDesc() { return requirementDesc; }
    public void setRequirementDesc(String requirementDesc) { this.requirementDesc = requirementDesc; }
    public String getRequiredAt() { return requiredAt; }
    public void setRequiredAt(String requiredAt) { this.requiredAt = requiredAt; }
    public String getLocationId() { return locationId; }
    public void setLocationId(String locationId) { this.locationId = locationId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAssignedTo() { return assignedTo; }
    public void setAssignedTo(String assignedTo) { this.assignedTo = assignedTo; }
    public String getResultNote() { return resultNote; }
    public void setResultNote(String resultNote) { this.resultNote = resultNote; }
}
