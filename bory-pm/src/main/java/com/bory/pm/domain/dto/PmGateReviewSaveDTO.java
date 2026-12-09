package com.bory.pm.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;

/**
 * 项目阶段评审提交请求
 *
 * @author bory
 * @date 2026-12-08
 */
public class PmGateReviewSaveDTO
{
    /** 新增时必填 */
    private Long projectId;
    /** 评审关联阶段，必填（pm_project_gate_review.phase_id NOT NULL） */
    private Long phaseId;
    /** ENTRY/EXIT/ADHOC，不传默认 EXIT */
    private String reviewType;
    /** 字典 erp_pm_gate_result：PASS/CONDITIONAL_PASS/FAIL */
    private String reviewResult;
    private String reviewSummary;
    /** 不传默认当前登录人 */
    private Long reviewerUserId;
    /** 不传默认当前时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
    /** 有条件通过时的整改项（JSON 文本） */
    private String conditionItems;
    private String remark;

    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getReviewType() { return reviewType; }
    public void setReviewType(String reviewType) { this.reviewType = reviewType; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewSummary() { return reviewSummary; }
    public void setReviewSummary(String reviewSummary) { this.reviewSummary = reviewSummary; }
    public Long getReviewerUserId() { return reviewerUserId; }
    public void setReviewerUserId(Long reviewerUserId) { this.reviewerUserId = reviewerUserId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getConditionItems() { return conditionItems; }
    public void setConditionItems(String conditionItems) { this.conditionItems = conditionItems; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
}
