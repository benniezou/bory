package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.time.LocalDate;

/**
 * 项目问题风险表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_issue")
public class PmProjectIssue extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 关联阶段 */
    @TableField("phase_id")
    private Long phaseId;
    /** 关联任务 */
    @TableField("task_id")
    private Long taskId;
    /** 问题编号 */
    @TableField("issue_no")
    private String issueNo;
    /** 问题类型 */
    @TableField("issue_type")
    private String issueType;
    /** 严重程度 */
    @TableField("severity")
    private String severity;
    /** 问题标题 */
    @TableField("title")
    private String title;
    /** 问题描述 */
    @TableField("description")
    private String description;
    /** 影响范围 */
    @TableField("impact_scope")
    private String impactScope;
    /** 临时措施 */
    @TableField("temporary_action")
    private String temporaryAction;
    /** 根因分析 */
    @TableField("root_cause")
    private String rootCause;
    /** 解决方案 */
    @TableField("solution")
    private String solution;
    /** 责任人，可跨部门 */
    @TableField("owner_user_id")
    private Long ownerUserId;
    /** 计划解决日期 */
    @TableField("plan_resolve_date")
    private LocalDate planResolveDate;
    /** 实际解决日期 */
    @TableField("actual_resolve_date")
    private LocalDate actualResolveDate;
    /** 问题状态 */
    @TableField("status")
    private String status;
    /** 关闭人 */
    @TableField("closed_by")
    private Long closedBy;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    /** 乐观锁版本号(本仓已注册 OptimisticLockerInnerInterceptor，@Version 生效；0 行更新由 OptimisticLockUtils.checkUpdated 转冲突) */
    @Version
    @TableField("version")
    private Integer version;
    /** 删除标志(0存在 2删除) */
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public Long getTaskId() { return taskId; }
    public void setTaskId(Long taskId) { this.taskId = taskId; }
    public String getIssueNo() { return issueNo; }
    public void setIssueNo(String issueNo) { this.issueNo = issueNo; }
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
    public LocalDate getActualResolveDate() { return actualResolveDate; }
    public void setActualResolveDate(LocalDate actualResolveDate) { this.actualResolveDate = actualResolveDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
