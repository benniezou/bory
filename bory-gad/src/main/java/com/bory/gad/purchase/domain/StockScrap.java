package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政物品报废单（表 gad_stock_scrap，GAD-02.2.6）。
 *
 * <p>状态：DRAFT → SUBMITTED → APPROVED/REJECTED → POSTED，以及 CANCELLED/REVERSED。
 * 审核通过时把报废数量转入 SCRAP_HOLD（frozen_qty，可用减少、现存不变）；
 * 处置确认（POSTED）才同时扣减 on_hand 与 frozen 并生成 SCRAP 出库流水。
 */
@TableName("gad_stock_scrap")
public class StockScrap implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_APPROVED = "APPROVED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_POSTED = "POSTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String STATUS_REVERSED = "REVERSED";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String DISPOSAL_DISCARD = "DISCARD";

    public static final String DISPOSAL_RECYCLE = "RECYCLE";

    public static final String DISPOSAL_OTHER = "OTHER";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("scrap_no")
    private String scrapNo;

    @TableField("scrap_date")
    private LocalDateTime scrapDate;

    @TableField("applicant_id")
    private Long applicantId;

    @TableField("scrap_reason")
    private String scrapReason;

    /** DISCARD/RECYCLE/OTHER */
    @TableField("disposal_method")
    private String disposalMethod;

    /** DRAFT/SUBMITTED/APPROVED/REJECTED/POSTED/CANCELLED/REVERSED */
    @TableField("status")
    private String status;

    @TableField("submitted_at")
    private LocalDateTime submittedAt;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("review_result")
    private String reviewResult;

    @TableField("review_comment")
    private String reviewComment;

    @TableField("confirmed_by")
    private Long confirmedBy;

    @TableField("confirmed_at")
    private LocalDateTime confirmedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getScrapNo() { return scrapNo; }
    public void setScrapNo(String scrapNo) { this.scrapNo = scrapNo; }
    public LocalDateTime getScrapDate() { return scrapDate; }
    public void setScrapDate(LocalDateTime scrapDate) { this.scrapDate = scrapDate; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public String getScrapReason() { return scrapReason; }
    public void setScrapReason(String scrapReason) { this.scrapReason = scrapReason; }
    public String getDisposalMethod() { return disposalMethod; }
    public void setDisposalMethod(String disposalMethod) { this.disposalMethod = disposalMethod; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public String getReviewComment() { return reviewComment; }
    public void setReviewComment(String reviewComment) { this.reviewComment = reviewComment; }
    public Long getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Long confirmedBy) { this.confirmedBy = confirmedBy; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
