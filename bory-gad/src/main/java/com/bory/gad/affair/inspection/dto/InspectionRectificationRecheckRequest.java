package com.bory.gad.affair.inspection.dto;

/** 巡检整改复查请求（decision：PASS/FAIL）。 */
public class InspectionRectificationRecheckRequest {

    private String decision;

    private String remark;

    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
