package com.bory.gad.meeting.booking.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GAD 会议人工审核历史（gad_meeting_review_history）。
 */
@TableName("gad_meeting_review_history")
public class MeetingReviewHistory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    /** APPLICATION/BOOKING/ARRANGEMENT */
    @TableField("business_type")
    private String businessType;

    @TableField("business_id")
    private Long businessId;

    @TableField("review_sequence")
    private Integer reviewSequence;

    /** APPROVED/REJECTED/RETURNED */
    @TableField("review_result")
    private String reviewResult;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("review_comment")
    private String reviewComment;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("attachment_relation_id")
    private Long attachmentRelationId;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Integer getReviewSequence() { return reviewSequence; }
    public void setReviewSequence(Integer reviewSequence) { this.reviewSequence = reviewSequence; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public Long getAttachmentRelationId() { return attachmentRelationId; }
    public void setAttachmentRelationId(Long attachmentRelationId) { this.attachmentRelationId = attachmentRelationId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
