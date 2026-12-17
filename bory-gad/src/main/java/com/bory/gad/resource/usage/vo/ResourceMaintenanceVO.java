package com.bory.gad.resource.usage.vo;

import java.util.List;

/** 办公资源维护任务视图。 */
public class ResourceMaintenanceVO {

    private String id;
    private String companyId;
    private String maintenanceNo;
    private String resourceId;
    private String maintenanceType;
    private String sourceType;
    private String planStartAt;
    private String planEndAt;
    private String actualStartAt;
    private String actualEndAt;
    private String providerId;
    private String responsibleId;
    private String maintenanceContent;
    private String resultDescription;
    private String costAmount;
    private String currencyCode;
    private String status;
    private String acceptedBy;
    private String acceptedAt;
    private Integer ruleVersion;
    private String createdBy;
    private String createdAt;
    private String updatedAt;

    /** 维护项目明细（仅详情返回） */
    private List<ResourceMaintenanceLineVO> lines;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getMaintenanceNo() { return maintenanceNo; }
    public void setMaintenanceNo(String maintenanceNo) { this.maintenanceNo = maintenanceNo; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getMaintenanceType() { return maintenanceType; }
    public void setMaintenanceType(String maintenanceType) { this.maintenanceType = maintenanceType; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public String getPlanStartAt() { return planStartAt; }
    public void setPlanStartAt(String planStartAt) { this.planStartAt = planStartAt; }
    public String getPlanEndAt() { return planEndAt; }
    public void setPlanEndAt(String planEndAt) { this.planEndAt = planEndAt; }
    public String getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(String actualStartAt) { this.actualStartAt = actualStartAt; }
    public String getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(String actualEndAt) { this.actualEndAt = actualEndAt; }
    public String getProviderId() { return providerId; }
    public void setProviderId(String providerId) { this.providerId = providerId; }
    public String getResponsibleId() { return responsibleId; }
    public void setResponsibleId(String responsibleId) { this.responsibleId = responsibleId; }
    public String getMaintenanceContent() { return maintenanceContent; }
    public void setMaintenanceContent(String maintenanceContent) { this.maintenanceContent = maintenanceContent; }
    public String getResultDescription() { return resultDescription; }
    public void setResultDescription(String resultDescription) { this.resultDescription = resultDescription; }
    public String getCostAmount() { return costAmount; }
    public void setCostAmount(String costAmount) { this.costAmount = costAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAcceptedBy() { return acceptedBy; }
    public void setAcceptedBy(String acceptedBy) { this.acceptedBy = acceptedBy; }
    public String getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(String acceptedAt) { this.acceptedAt = acceptedAt; }
    public Integer getRuleVersion() { return ruleVersion; }
    public void setRuleVersion(Integer ruleVersion) { this.ruleVersion = ruleVersion; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
    public List<ResourceMaintenanceLineVO> getLines() { return lines; }
    public void setLines(List<ResourceMaintenanceLineVO> lines) { this.lines = lines; }
}
