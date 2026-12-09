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
 * 项目变更表
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_change")
public class PmProjectChange extends BaseEntity {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    /** 项目ID */
    @TableField("project_id")
    private Long projectId;
    /** 变更编号 */
    @TableField("change_no")
    private String changeNo;
    /** 变更类型 */
    @TableField("change_type")
    private String changeType;
    /** 变更原因 */
    @TableField("change_reason")
    private String changeReason;
    /** 变更前数据快照 */
    @TableField("before_data")
    private String beforeData;
    /** 变更后数据快照 */
    @TableField("after_data")
    private String afterData;
    /** 对交期、成本、品质和交付影响分析 */
    @TableField("impact_analysis")
    private String impactAnalysis;
    /** 申请人 */
    @TableField("applicant_user_id")
    private Long applicantUserId;
    /** 审核人 */
    @TableField("reviewer_user_id")
    private Long reviewerUserId;
    /** 审批状态 */
    @TableField("approval_status")
    private String approvalStatus;
    /** 生效时间 */
    @TableField("effective_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveAt;
    /** 关联需求记录 */
    @TableField("related_requirement_id")
    private Long relatedRequirementId;
    /** 关联同一BOM版本 */
    @TableField("related_bom_version_id")
    private Long relatedBomVersionId;
    /** 关联预算 */
    @TableField("related_budget_id")
    private Long relatedBudgetId;
    /** 审核意见 */
    @TableField("review_remark")
    private String reviewRemark;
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
    public String getChangeNo() { return changeNo; }
    public void setChangeNo(String changeNo) { this.changeNo = changeNo; }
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
    public Long getApplicantUserId() { return applicantUserId; }
    public void setApplicantUserId(Long applicantUserId) { this.applicantUserId = applicantUserId; }
    public Long getReviewerUserId() { return reviewerUserId; }
    public void setReviewerUserId(Long reviewerUserId) { this.reviewerUserId = reviewerUserId; }
    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public LocalDateTime getEffectiveAt() { return effectiveAt; }
    public void setEffectiveAt(LocalDateTime effectiveAt) { this.effectiveAt = effectiveAt; }
    public Long getRelatedRequirementId() { return relatedRequirementId; }
    public void setRelatedRequirementId(Long relatedRequirementId) { this.relatedRequirementId = relatedRequirementId; }
    public Long getRelatedBomVersionId() { return relatedBomVersionId; }
    public void setRelatedBomVersionId(Long relatedBomVersionId) { this.relatedBomVersionId = relatedBomVersionId; }
    public Long getRelatedBudgetId() { return relatedBudgetId; }
    public void setRelatedBudgetId(Long relatedBudgetId) { this.relatedBudgetId = relatedBudgetId; }
    public String getReviewRemark() { return reviewRemark; }
    public void setReviewRemark(String reviewRemark) { this.reviewRemark = reviewRemark; }
    public String getUpdateByName() { return updateByName; }
    public void setUpdateByName(String updateByName) { this.updateByName = updateByName; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
