package com.bory.gad.affair.inspection.dto;

/** 行政巡检计划状态变更请求。 */
public class InspectionPlanStatusRequest {

    private String targetStatus;

    public String getTargetStatus() { return targetStatus; }
    public void setTargetStatus(String targetStatus) { this.targetStatus = targetStatus; }
}
