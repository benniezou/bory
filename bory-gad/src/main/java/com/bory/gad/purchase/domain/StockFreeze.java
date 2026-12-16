package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政库存冻结记录（表 gad_stock_freeze，GAD-02.2.6）。
 *
 * <p>冻结占用 available → frozen（on_hand 不变）；解冻/取消恢复 frozen → available。
 * 状态：FROZEN → RELEASED / CANCELLED，均不回写 on_hand。
 */
@TableName("gad_stock_freeze")
public class StockFreeze implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String STATUS_FROZEN = "FROZEN";

    public static final String STATUS_RELEASED = "RELEASED";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final String SOURCE_COUNT = "COUNT";

    public static final String SOURCE_QUALITY = "QUALITY";

    public static final String SOURCE_EXCEPTION = "EXCEPTION";

    public static final String SOURCE_MANUAL = "MANUAL";

    public static final String SOURCE_OTHER = "OTHER";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("freeze_no")
    private String freezeNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("freeze_qty")
    private BigDecimal freezeQty;

    /** COUNT/QUALITY/EXCEPTION/MANUAL/OTHER */
    @TableField("source_type")
    private String sourceType;

    @TableField("source_business_id")
    private Long sourceBusinessId;

    @TableField("freeze_reason")
    private String freezeReason;

    /** FROZEN/RELEASED/CANCELLED */
    @TableField("status")
    private String status;

    @TableField("frozen_by")
    private Long frozenBy;

    @TableField("frozen_at")
    private LocalDateTime frozenAt;

    @TableField("released_by")
    private Long releasedBy;

    @TableField("released_at")
    private LocalDateTime releasedAt;

    @TableField("release_reason")
    private String releaseReason;

    @TableField("reviewer_id")
    private Long reviewerId;

    @TableField("reviewed_at")
    private LocalDateTime reviewedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getFreezeNo() { return freezeNo; }
    public void setFreezeNo(String freezeNo) { this.freezeNo = freezeNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public BigDecimal getFreezeQty() { return freezeQty; }
    public void setFreezeQty(BigDecimal freezeQty) { this.freezeQty = freezeQty; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getFreezeReason() { return freezeReason; }
    public void setFreezeReason(String freezeReason) { this.freezeReason = freezeReason; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getFrozenBy() { return frozenBy; }
    public void setFrozenBy(Long frozenBy) { this.frozenBy = frozenBy; }
    public LocalDateTime getFrozenAt() { return frozenAt; }
    public void setFrozenAt(LocalDateTime frozenAt) { this.frozenAt = frozenAt; }
    public Long getReleasedBy() { return releasedBy; }
    public void setReleasedBy(Long releasedBy) { this.releasedBy = releasedBy; }
    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }
    public String getReleaseReason() { return releaseReason; }
    public void setReleaseReason(String releaseReason) { this.releaseReason = releaseReason; }
    public Long getReviewerId() { return reviewerId; }
    public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public void setReviewedAt(LocalDateTime reviewedAt) { this.reviewedAt = reviewedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
