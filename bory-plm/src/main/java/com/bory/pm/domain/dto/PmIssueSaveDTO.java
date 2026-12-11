package com.bory.pm.domain.dto;

import java.time.LocalDate;

/**
 * 项目问题新增/编辑请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmIssueSaveDTO
{
    /** 编辑时必填 */
    private Long id;
    /** 编辑时必填（乐观锁） */
    private Integer version;
    /** 新增时必填 */
    private Long projectId;
    private Long phaseId;
    private Long taskId;
    /** 字典 erp_pm_issue_type */
    private String issueType;
    /** 字典 erp_pm_issue_severity */
    private String severity;
    private String title;
    private String description;
    private String impactScope;
    private String temporaryAction;
    private String rootCause;
    private String solution;
    /** 问题责任人，新增必填 */
    private Long ownerUserId;
    private LocalDate planResolveDate;
    private String remark;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getImpactScope() { return impactScope; }
    public void setImpactScope(String impactScope) { this.impactScope = impactScope; }
    public String getTemporaryAction() { return temporaryAction; }
    public void setTemporaryAction(String temporaryAction) { this.temporaryAction = temporaryAction; }
    public String getRootCause() { return rootCause; }
    public void setRootCause(String rootCause) { this.rootCause = rootCause; }
    public String getSolution() { return solution; }
    public void setSolution(String solution) { this.solution = solution; }
    public Long getOwnerUserId() { return ownerUserId; }
    public void setOwnerUserId(Long ownerUserId) { this.ownerUserId = ownerUserId; }
    public LocalDate getPlanResolveDate() { return planResolveDate; }
    public void setPlanResolveDate(LocalDate planResolveDate) { this.planResolveDate = planResolveDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
