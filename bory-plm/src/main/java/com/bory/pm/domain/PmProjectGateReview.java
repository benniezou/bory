package com.bory.pm.domain;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 项目阶段评审履历
 *
 * @author bory
 * @date 2026-12-08
 */
@TableName("pm_project_gate_review")
public class PmProjectGateReview {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    @TableField("project_id")
    private Long projectId;
    @TableField("phase_id")
    private Long phaseId;
    @TableField("review_no")
    private String reviewNo;
    /** ENTRY/EXIT/ADHOC */
    @TableField("review_type")
    private String reviewType;
    /** PASS/CONDITIONAL_PASS/FAIL */
    @TableField("review_result")
    private String reviewResult;
    @TableField("review_summary")
    private String reviewSummary;
    @TableField("reviewer_user_id")
    private Long reviewerUserId;
    @TableField("reviewed_at")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewedAt;
    /** 有条件通过时的整改项 */
    @TableField("condition_items")
    private String conditionItems;
    @TableField("next_phase_allowed")
    private Integer nextPhaseAllowed;
    @TableField(value = "create_by", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Date gmtCreate;
    @TableField("remark")
    private String remark;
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
    public Long getPhaseId() { return phaseId; }
    public void setPhaseId(Long phaseId) { this.phaseId = phaseId; }
    public String getReviewNo() { return reviewNo; }
    public void setReviewNo(String reviewNo) { this.reviewNo = reviewNo; }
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
    public Integer getNextPhaseAllowed() { return nextPhaseAllowed; }
    public void setNextPhaseAllowed(Integer nextPhaseAllowed) { this.nextPhaseAllowed = nextPhaseAllowed; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public Date getGmtCreate() { return gmtCreate; }
    public void setGmtCreate(Date gmtCreate) { this.gmtCreate = gmtCreate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Integer getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Integer isDeleted) { this.isDeleted = isDeleted; }
}
