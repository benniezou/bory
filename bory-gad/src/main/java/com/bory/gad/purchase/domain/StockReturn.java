package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政物品退库单（表 gad_stock_return，GAD-02.2.3）。
 *
 * <p>双状态单据：业务维度 {@code status}（DRAFT/SUBMITTED/CONFIRMED/REJECTED/CANCELLED/REVERSED），
 * 审核（检查）维度落 {@code reviewResult}（ACCEPTED/REJECTED/PARTIAL）。
 *
 * <p>{@code return_type} 两类语义严格隔离（02.5.3.1 裁决 6）：
 * STOCK_RETURN 领用退库（本模块产生）/ ACCEPTANCE_RETURN 验收不合格退回（验收线产生，本模块只读不写）。
 * 本表没有 version_no 列，主表流转用状态条件更新做 CAS。
 */
@TableName("gad_stock_return")
public class StockReturn implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_CONFIRMED = "CONFIRMED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String STATUS_REVERSED = "REVERSED";

    public static final String TYPE_STOCK_RETURN = "STOCK_RETURN";

    public static final String TYPE_ACCEPTANCE_RETURN = "ACCEPTANCE_RETURN";

    public static final String REVIEW_ACCEPTED = "ACCEPTED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String REVIEW_PARTIAL = "PARTIAL";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("return_no")
    private String returnNo;

    @TableField("return_date")
    private LocalDateTime returnDate;

    @TableField("issue_id")
    private Long issueId;

    @TableField("returner_id")
    private Long returnerId;

    @TableField("return_reason")
    private String returnReason;

    /** STOCK_RETURN / ACCEPTANCE_RETURN，语义不得混用 */
    @TableField("return_type")
    private String returnType;

    @TableField("acceptance_line_id")
    private Long acceptanceLineId;

    @TableField("status")
    private String status;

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

    @TableLogic(value = "0", delval = "2")
    @TableField("del_flag")
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getReturnNo() { return returnNo; }
    public void setReturnNo(String returnNo) { this.returnNo = returnNo; }
    public LocalDateTime getReturnDate() { return returnDate; }
    public void setReturnDate(LocalDateTime returnDate) { this.returnDate = returnDate; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Long getReturnerId() { return returnerId; }
    public void setReturnerId(Long returnerId) { this.returnerId = returnerId; }
    public String getReturnReason() { return returnReason; }
    public void setReturnReason(String returnReason) { this.returnReason = returnReason; }
    public String getReturnType() { return returnType; }
    public void setReturnType(String returnType) { this.returnType = returnType; }
    public Long getAcceptanceLineId() { return acceptanceLineId; }
    public void setAcceptanceLineId(Long acceptanceLineId) { this.acceptanceLineId = acceptanceLineId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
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
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
