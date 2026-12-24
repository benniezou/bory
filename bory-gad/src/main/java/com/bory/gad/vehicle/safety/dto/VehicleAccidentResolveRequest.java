package com.bory.gad.vehicle.safety.dto;

/** 车辆事故解决请求（调查结论必填，整改措施可选）。 */
public class VehicleAccidentResolveRequest {

    private String investigationResult;

    private String correctiveAction;

    private String reason;

    public String getInvestigationResult() { return investigationResult; }
    public void setInvestigationResult(String investigationResult) { this.investigationResult = investigationResult; }
    public String getCorrectiveAction() { return correctiveAction; }
    public void setCorrectiveAction(String correctiveAction) { this.correctiveAction = correctiveAction; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
