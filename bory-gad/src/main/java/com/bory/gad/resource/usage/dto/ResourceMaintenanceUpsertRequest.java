package com.bory.gad.resource.usage.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 办公资源维护任务新增/修改请求。
 */
public class ResourceMaintenanceUpsertRequest {

    private Long companyId;
    private Long resourceId;
    private String maintenanceType;
    private String sourceType;
    private LocalDateTime planStartAt;
    private LocalDateTime planEndAt;
    private Long providerId;
    private Long responsibleId;
    private String maintenanceContent;
    private String resultDescription;
    private BigDecimal costAmount;
    private String currencyCode;
    private Integer ruleVersion;
    private List<ResourceMaintenanceLineRequest> lines;

    public Long getCompanyId() {
        return companyId;
    }

    public void setCompanyId(Long companyId) {
        this.companyId = companyId;
    }

    public Long getResourceId() {
        return resourceId;
    }

    public void setResourceId(Long resourceId) {
        this.resourceId = resourceId;
    }

    public String getMaintenanceType() {
        return maintenanceType;
    }

    public void setMaintenanceType(String maintenanceType) {
        this.maintenanceType = maintenanceType;
    }

    public String getSourceType() {
        return sourceType;
    }

    public void setSourceType(String sourceType) {
        this.sourceType = sourceType;
    }

    public LocalDateTime getPlanStartAt() {
        return planStartAt;
    }

    public void setPlanStartAt(LocalDateTime planStartAt) {
        this.planStartAt = planStartAt;
    }

    public LocalDateTime getPlanEndAt() {
        return planEndAt;
    }

    public void setPlanEndAt(LocalDateTime planEndAt) {
        this.planEndAt = planEndAt;
    }

    public Long getProviderId() {
        return providerId;
    }

    public void setProviderId(Long providerId) {
        this.providerId = providerId;
    }

    public Long getResponsibleId() {
        return responsibleId;
    }

    public void setResponsibleId(Long responsibleId) {
        this.responsibleId = responsibleId;
    }

    public String getMaintenanceContent() {
        return maintenanceContent;
    }

    public void setMaintenanceContent(String maintenanceContent) {
        this.maintenanceContent = maintenanceContent;
    }

    public String getResultDescription() {
        return resultDescription;
    }

    public void setResultDescription(String resultDescription) {
        this.resultDescription = resultDescription;
    }

    public BigDecimal getCostAmount() {
        return costAmount;
    }

    public void setCostAmount(BigDecimal costAmount) {
        this.costAmount = costAmount;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode) {
        this.currencyCode = currencyCode;
    }

    public Integer getRuleVersion() {
        return ruleVersion;
    }

    public void setRuleVersion(Integer ruleVersion) {
        this.ruleVersion = ruleVersion;
    }

    public List<ResourceMaintenanceLineRequest> getLines() {
        return lines;
    }

    public void setLines(List<ResourceMaintenanceLineRequest> lines) {
        this.lines = lines;
    }
}
