package com.bory.gad.affair.inspection.vo;

/** 行政巡检结果明细视图。 */
public class InspectionResultVO {

    private String id;

    private String inspectionRecordId;

    private String inspectionItemId;

    private String itemNameSnapshot;

    private String valueRange;

    private String resultValue;

    private String obtainedValue;

    private String actualValue;

    private String resultStatus;

    private String problemDescription;

    private Integer rectificationRequired;

    private String fileRelationId;

    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getInspectionRecordId() { return inspectionRecordId; }
    public void setInspectionRecordId(String inspectionRecordId) { this.inspectionRecordId = inspectionRecordId; }
    public String getInspectionItemId() { return inspectionItemId; }
    public void setInspectionItemId(String inspectionItemId) { this.inspectionItemId = inspectionItemId; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getValueRange() { return valueRange; }
    public void setValueRange(String valueRange) { this.valueRange = valueRange; }
    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }
    public String getObtainedValue() { return obtainedValue; }
    public void setObtainedValue(String obtainedValue) { this.obtainedValue = obtainedValue; }
    public String getActualValue() { return actualValue; }
    public void setActualValue(String actualValue) { this.actualValue = actualValue; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getProblemDescription() { return problemDescription; }
    public void setProblemDescription(String problemDescription) { this.problemDescription = problemDescription; }
    public Integer getRectificationRequired() { return rectificationRequired; }
    public void setRectificationRequired(Integer rectificationRequired) { this.rectificationRequired = rectificationRequired; }
    public String getFileRelationId() { return fileRelationId; }
    public void setFileRelationId(String fileRelationId) { this.fileRelationId = fileRelationId; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
