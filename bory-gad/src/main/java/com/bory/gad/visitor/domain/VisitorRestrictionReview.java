package com.bory.gad.visitor.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 访客限制名单复核历史（表 gad_visitor_restriction_review，追加式，不修改不删除）。
 */
@TableName("gad_visitor_restriction_review")
public class VisitorRestrictionReview implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_REJECT = "REJECT";

    public static final String ACTION_EXTEND = "EXTEND";

    public static final String ACTION_REVOKE = "REVOKE";

    public static final String RESULT_APPROVED = "APPROVED";

    public static final String RESULT_REJECTED = "REJECTED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("restriction_id")
    private Long restrictionId;

    @TableField("review_action")
    private String reviewAction;

    @TableField("review_result")
    private String reviewResult;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("review_reason")
    private String reviewReason;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getRestrictionId() { return restrictionId; }
    public void setRestrictionId(Long restrictionId) { this.restrictionId = restrictionId; }
    public String getReviewAction() { return reviewAction; }
    public void setReviewAction(String reviewAction) { this.reviewAction = reviewAction; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewReason() { return reviewReason; }
    public void setReviewReason(String reviewReason) { this.reviewReason = reviewReason; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
