package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 行政库存盘点单（表 gad_stock_count，GAD-02.2.5）。
 *
 * <p>状态：DRAFT → RELEASED → COUNTING → SUBMITTED → APPROVED/REJECTED → POSTED，
 * 以及 CANCELLED。释放（RELEASED）时按账面余额生成明细快照；盘点本身不改库存，
 * 差异只在过账（POSTED）时生成盘盈/盘亏调整流水。
 */
@TableName("gad_stock_count")
public class StockCount implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_RELEASED = "RELEASED";

    public static final String STATUS_COUNTING = "COUNTING";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_APPROVED = "APPROVED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_POSTED = "POSTED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String TYPE_PERIODIC = "PERIODIC";

    public static final String TYPE_TEMPORARY = "TEMPORARY";

    public static final String TYPE_SPOT = "SPOT";

    public static final String SCOPE_COMPANY = "COMPANY";

    public static final String SCOPE_LOCATION = "LOCATION";

    public static final String SCOPE_CATEGORY = "CATEGORY";

    public static final String SCOPE_ITEM = "ITEM";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("count_no")
    private String countNo;

    /** PERIODIC/TEMPORARY/SPOT */
    @TableField("count_type")
    private String countType;

    /** COMPANY/LOCATION/CATEGORY/ITEM */
    @TableField("count_scope")
    private String countScope;

    @TableField("location_id")
    private Long locationId;

    @TableField("category_id")
    private Long categoryId;

    @TableField("planned_at")
    private LocalDateTime plannedAt;

    @TableField("snapshot_at")
    private LocalDateTime snapshotAt;

    /** DRAFT/RELEASED/COUNTING/SUBMITTED/APPROVED/REJECTED/POSTED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("freeze_stock")
    private Integer freezeStock;

    @TableField("owner_id")
    private Long ownerId;

    @TableField("submitted_by")
    private Long submittedBy;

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

    @TableField("posted_at")
    private LocalDateTime postedAt;

    @TableField("remark")
    private String remark;

    @TableField("created_by")
    private Long createdBy;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getCountNo() { return countNo; }
    public void setCountNo(String countNo) { this.countNo = countNo; }
    public String getCountType() { return countType; }
    public void setCountType(String countType) { this.countType = countType; }
    public String getCountScope() { return countScope; }
    public void setCountScope(String countScope) { this.countScope = countScope; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public LocalDateTime getPlannedAt() { return plannedAt; }
    public void setPlannedAt(LocalDateTime plannedAt) { this.plannedAt = plannedAt; }
    public LocalDateTime getSnapshotAt() { return snapshotAt; }
    public void setSnapshotAt(LocalDateTime snapshotAt) { this.snapshotAt = snapshotAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getFreezeStock() { return freezeStock; }
    public void setFreezeStock(Integer freezeStock) { this.freezeStock = freezeStock; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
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
    public LocalDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(LocalDateTime postedAt) { this.postedAt = postedAt; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
