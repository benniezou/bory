package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政库存业务冲销记录（表 gad_stock_reversal）。
 *
 * <p>针对已过账库存流水生成反向流水：原方向 OUT 冲销回补可用/现存，原方向 IN 冲销扣回
 * （不足时拒绝）。状态：DRAFT → SUBMITTED → APPROVED/REJECTED → POSTED，以及 CANCELLED。
 */
@TableName("gad_stock_reversal")
public class StockReversal implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_APPROVED = "APPROVED";

    public static final String STATUS_POSTED = "POSTED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String TYPE_FULL = "FULL";

    public static final String TYPE_PARTIAL = "PARTIAL";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("reversal_no")
    private String reversalNo;

    @TableField("original_type")
    private String originalType;

    @TableField("original_business_id")
    private Long originalBusinessId;

    @TableField("original_line_id")
    private Long originalLineId;

    @TableField("original_transaction_id")
    private Long originalTransactionId;

    @TableField("reversal_reason")
    private String reversalReason;

    /** FULL/PARTIAL */
    @TableField("reversal_type")
    private String reversalType;

    @TableField("reversal_qty")
    private BigDecimal reversalQty;

    /** DRAFT/SUBMITTED/APPROVED/POSTED/REJECTED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("applicant_id")
    private Long applicantId;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("review_result")
    private String reviewResult;

    @TableField("posted_at")
    private LocalDateTime postedAt;

    @TableField("reversal_transaction_id")
    private Long reversalTransactionId;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReversalNo() { return reversalNo; }
    public void setReversalNo(String reversalNo) { this.reversalNo = reversalNo; }
    public String getOriginalType() { return originalType; }
    public void setOriginalType(String originalType) { this.originalType = originalType; }
    public Long getOriginalBusinessId() { return originalBusinessId; }
    public void setOriginalBusinessId(Long originalBusinessId) { this.originalBusinessId = originalBusinessId; }
    public Long getOriginalLineId() { return originalLineId; }
    public void setOriginalLineId(Long originalLineId) { this.originalLineId = originalLineId; }
    public Long getOriginalTransactionId() { return originalTransactionId; }
    public void setOriginalTransactionId(Long originalTransactionId) { this.originalTransactionId = originalTransactionId; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public String getReversalType() { return reversalType; }
    public void setReversalType(String reversalType) { this.reversalType = reversalType; }
    public BigDecimal getReversalQty() { return reversalQty; }
    public void setReversalQty(BigDecimal reversalQty) { this.reversalQty = reversalQty; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getApplicantId() { return applicantId; }
    public void setApplicantId(Long applicantId) { this.applicantId = applicantId; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public String getReviewResult() { return reviewResult; }
    public void setReviewResult(String reviewResult) { this.reviewResult = reviewResult; }
    public LocalDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(LocalDateTime postedAt) { this.postedAt = postedAt; }
    public Long getReversalTransactionId() { return reversalTransactionId; }
    public void setReversalTransactionId(Long reversalTransactionId) { this.reversalTransactionId = reversalTransactionId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
