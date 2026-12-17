package com.bory.gad.resource.usage.vo;

/** 办公资源检查记录视图。 */
public class ResourceInspectionVO {

    private String id;
    private String companyId;
    private String inspectionNo;
    private String resourceId;
    private String inspectionType;
    private String plannedAt;
    private String inspectedAt;
    private String inspectorId;
    private String resultStatus;
    private String findingDescription;
    private String correctiveAction;
    private String nextInspectionAt;
    private Integer ruleVersion;
    private String status;
    private String createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getInspectionNo() { return inspectionNo; }
    public void setInspectionNo(String inspectionNo) { this.inspectionNo = inspectionNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getInspectionType() { return inspectionType; }
    public void setInspectionType(String inspectionType) { this.inspectionType = inspectionType; }
    public String getPlannedAt() { return plannedAt; }
    public void setPlannedAt(String plannedAt) { this.plannedAt = plannedAt; }
    public String getInspectedAt() { return inspectedAt; }
    public void setInspectedAt(String inspectedAt) { this.inspectedAt = inspectedAt; }
    public String getInspectorId() { return inspectorId; }
    public void setInspectorId(String inspectorId) { this.inspectorId = inspectorId; }
    public String getResultStatus() { return resultStatus; }
    public void setResultStatus(String resultStatus) { this.resultStatus = resultStatus; }
    public String getFindingDescription() { return findingDescription; }
    public void setFindingDescription(String findingDescription) { this.findingDescription = findingDescription; }
    public String getCorrectiveAction() { return correctiveAction; }
    public void setCorrectiveAction(String correctiveAction) { this.correctiveAction = correctiveAction; }
    public String getNextInspectionAt() { return nextInspectionAt; }
    public void setNextInspectionAt(String nextInspectionAt) { this.nextInspectionAt = nextInspectionAt; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
