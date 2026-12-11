package com.bory.pm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 项目变更新增/编辑请求（变更前后数据以 JSON 文本提交）
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmChangeSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    /** 字典 erp_pm_change_type */
    private String changeType;
    private String changeReason;
    /** 变更前数据快照（JSON 文本） */
    private String beforeData;
    /** 变更后数据快照（JSON 文本） */
    private String afterData;
    /** 对交期、成本、品质和交付影响分析 */
    private String impactAnalysis;
    private Long reviewerUserId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    private Long relatedRequirementId;
    private Long relatedBomVersionId;
    private Long relatedBudgetId;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public String getBeforeData() { return beforeData; }
    public void setBeforeData(String beforeData) { this.beforeData = beforeData; }
    public String getAfterData() { return afterData; }
    public void setAfterData(String afterData) { this.afterData = afterData; }
    public String getImpactAnalysis() { return impactAnalysis; }
    public void setImpactAnalysis(String impactAnalysis) { this.impactAnalysis = impactAnalysis; }
    public Long getReviewerUserId() { return reviewerUserId; }
    public void setReviewerUserId(Long reviewerUserId) { this.reviewerUserId = reviewerUserId; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public Long getRelatedRequirementId() { return relatedRequirementId; }
    public void setRelatedRequirementId(Long relatedRequirementId) { this.relatedRequirementId = relatedRequirementId; }
    public Long getRelatedBomVersionId() { return relatedBomVersionId; }
    public void setRelatedBomVersionId(Long relatedBomVersionId) { this.relatedBomVersionId = relatedBomVersionId; }
    public Long getRelatedBudgetId() { return relatedBudgetId; }
    public void setRelatedBudgetId(Long relatedBudgetId) { this.relatedBudgetId = relatedBudgetId; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
