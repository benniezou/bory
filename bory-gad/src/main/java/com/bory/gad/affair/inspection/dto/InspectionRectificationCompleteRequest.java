package com.bory.gad.affair.inspection.dto;

/** 巡检整改提交完成请求。 */
public class InspectionRectificationCompleteRequest {

    private String completionDescription;

    public String getCompletionDescription() { return completionDescription; }
    public void setCompletionDescription(String completionDescription) { this.completionDescription = completionDescription; }
}
