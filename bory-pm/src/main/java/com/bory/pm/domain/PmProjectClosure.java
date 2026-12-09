package com.bory.pm.domain;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.bory.common.core.domain.BaseEntity;
import java.time.LocalDateTime;

/**
 * 项目严格结项记录
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_closure")
public class PmProjectClosure extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    @TableField("project_id")
    private Long projectId;
    @TableField("closure_no")
    private String closureNo;
    /** CHECKING/READY/CLOSED/REJECTED */
    @TableField("closure_status")
    private String closureStatus;
    /** 结项检查项及检查结果快照 */
    @TableField("checklist_snapshot")
    private String checklistSnapshot;
    @TableField("deliverable_complete")
    private Integer deliverableComplete;
    @TableField("unresolved_issue_count")
    private Integer unresolvedIssueCount;
    @TableField("unconfirmed_cost_count")
    private Integer unconfirmedCostCount;
    @TableField("budget_reconciled")
    private Integer budgetReconciled;
    @TableField("bom_consistent")
    private Integer bomConsistent;
    @TableField("summary")
    private String summary;
    @TableField("lessons_learned")
    private String lessonsLearned;
    @TableField("residual_risk")
    private String residualRisk;
    @TableField("requested_by")
    private Long requestedBy;
    @TableField("requested_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime requestedAt;
    @TableField("closed_by")
    private Long closedBy;
    @TableField("closed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime closedAt;
    /** 更新者姓名 */
    @TableField(value = "update_by_name", fill = FieldFill.INSERT_UPDATE)
    private String updateByName;
    @Version
    @TableField("version")
    private Integer version;
    @TableLogic(value = "0", delval = "2")
    @TableField("is_deleted")
    private Integer isDeleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public String getClosureNo() { return closureNo; }
    public void setClosureNo(String closureNo) { this.closureNo = closureNo; }
    public String getClosureStatus() { return closureStatus; }
    public void setClosureStatus(String closureStatus) { this.closureStatus = closureStatus; }
    public String getChecklistSnapshot() { return checklistSnapshot; }
    public void setChecklistSnapshot(String checklistSnapshot) { this.checklistSnapshot = checklistSnapshot; }
    public Integer getDeliverableComplete() { return deliverableComplete; }
    public void setDeliverableComplete(Integer deliverableComplete) { this.deliverableComplete = deliverableComplete; }
    public Integer getUnresolvedIssueCount() { return unresolvedIssueCount; }
    public void setUnresolvedIssueCount(Integer unresolvedIssueCount) { this.unresolvedIssueCount = unresolvedIssueCount; }
    public Integer getUnconfirmedCostCount() { return unconfirmedCostCount; }
    public void setUnconfirmedCostCount(Integer unconfirmedCostCount) { this.unconfirmedCostCount = unconfirmedCostCount; }
    public Integer getBudgetReconciled() { return budgetReconciled; }
    public void setBudgetReconciled(Integer budgetReconciled) { this.budgetReconciled = budgetReconciled; }
    public Integer getBomConsistent() { return bomConsistent; }
    public void setBomConsistent(Integer bomConsistent) { this.bomConsistent = bomConsistent; }
    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }
    public String getLessonsLearned() { return lessonsLearned; }
    public void setLessonsLearned(String lessonsLearned) { this.lessonsLearned = lessonsLearned; }
    public String getResidualRisk() { return residualRisk; }
    public void setResidualRisk(String residualRisk) { this.residualRisk = residualRisk; }
    public Long getRequestedBy() { return requestedBy; }
    public void setRequestedBy(Long requestedBy) { this.requestedBy = requestedBy; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
    public Long getClosedBy() { return closedBy; }
    public void setClosedBy(Long closedBy) { this.closedBy = closedBy; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
