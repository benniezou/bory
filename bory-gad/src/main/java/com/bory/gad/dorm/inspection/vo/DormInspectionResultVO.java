package com.bory.gad.dorm.inspection.vo;

/** 宿舍检查结果明细视图。 */
public class DormInspectionResultVO {

    private String id;
    private String inspectionId;
    private String inspectionItemId;
    private String itemNameSnapshot;
    private String resultValue;
    private String score;
    private String findingDescription;
    private Integer rectificationRequired;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getInspectionId() { return inspectionId; }
    public void setInspectionId(String inspectionId) { this.inspectionId = inspectionId; }
    public String getInspectionItemId() { return inspectionItemId; }
    public void setInspectionItemId(String inspectionItemId) { this.inspectionItemId = inspectionItemId; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }
    public String getScore() { return score; }
    public void setScore(String score) { this.score = score; }
    public String getFindingDescription() { return findingDescription; }
    public void setFindingDescription(String findingDescription) { this.findingDescription = findingDescription; }
    public Integer getRectificationRequired() { return rectificationRequired; }
    public void setRectificationRequired(Integer rectificationRequired) { this.rectificationRequired = rectificationRequired; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
