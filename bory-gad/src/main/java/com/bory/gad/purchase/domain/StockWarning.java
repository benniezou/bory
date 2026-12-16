package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政库存预警记录（表 gad_stock_warning，GAD-02.2.7）。
 *
 * <p>类型对齐库列：LOW_STOCK / OUT_OF_STOCK / OVER_STOCK / OTHER；
 * 状态：OPEN → ACKNOWLEDGED → PROCESSING → CLOSED，或 OPEN/ACKNOWLEDGED → IGNORED，
 * CLOSED/IGNORED 可 REOPEN。预警处理不改任何库存数量。
 */
@TableName("gad_stock_warning")
public class StockWarning implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String TYPE_LOW_STOCK = "LOW_STOCK";

    public static final String TYPE_OUT_OF_STOCK = "OUT_OF_STOCK";

    public static final String TYPE_OVER_STOCK = "OVER_STOCK";

    public static final String TYPE_OTHER = "OTHER";

    public static final String LEVEL_LOW = "LOW";

    public static final String LEVEL_MEDIUM = "MEDIUM";

    public static final String LEVEL_HIGH = "HIGH";

    public static final String LEVEL_CRITICAL = "CRITICAL";

    public static final String STATUS_OPEN = "OPEN";

    public static final String STATUS_ACKNOWLEDGED = "ACKNOWLEDGED";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_CLOSED = "CLOSED";

    public static final String STATUS_IGNORED = "IGNORED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("warning_no")
    private String warningNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    /** LOW_STOCK/OUT_OF_STOCK/OVER_STOCK/OTHER */
    @TableField("warning_type")
    private String warningType;

    /** LOW/MEDIUM/HIGH/CRITICAL */
    @TableField("warning_level")
    private String warningLevel;

    @TableField("current_qty")
    private BigDecimal currentQty;

    @TableField("threshold_qty")
    private BigDecimal thresholdQty;

    @TableField("suggested_qty")
    private BigDecimal suggestedQty;

    /** OPEN/ACKNOWLEDGED/PROCESSING/CLOSED/IGNORED */
    @TableField("status")
    private String status;

    @TableField("triggered_at")
    private LocalDateTime triggeredAt;

    @TableField("acknowledged_by")
    private Long acknowledgedBy;

    @TableField("acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @TableField("handled_by")
    private Long handledBy;

    @TableField("handled_at")
    private LocalDateTime handledAt;

    @TableField("handling_result")
    private String handlingResult;

    @TableField("related_request_id")
    private Long relatedRequestId;

    @TableField("closed_at")
    private LocalDateTime closedAt;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getWarningNo() { return warningNo; }
    public void setWarningNo(String warningNo) { this.warningNo = warningNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getWarningType() { return warningType; }
    public void setWarningType(String warningType) { this.warningType = warningType; }
    public String getWarningLevel() { return warningLevel; }
    public void setWarningLevel(String warningLevel) { this.warningLevel = warningLevel; }
    public BigDecimal getCurrentQty() { return currentQty; }
    public void setCurrentQty(BigDecimal currentQty) { this.currentQty = currentQty; }
    public BigDecimal getThresholdQty() { return thresholdQty; }
    public void setThresholdQty(BigDecimal thresholdQty) { this.thresholdQty = thresholdQty; }
    public BigDecimal getSuggestedQty() { return suggestedQty; }
    public void setSuggestedQty(BigDecimal suggestedQty) { this.suggestedQty = suggestedQty; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getTriggeredAt() { return triggeredAt; }
    public void setTriggeredAt(LocalDateTime triggeredAt) { this.triggeredAt = triggeredAt; }
    public Long getAcknowledgedBy() { return acknowledgedBy; }
    public void setAcknowledgedBy(Long acknowledgedBy) { this.acknowledgedBy = acknowledgedBy; }
    public LocalDateTime getAcknowledgedAt() { return acknowledgedAt; }
    public void setAcknowledgedAt(LocalDateTime acknowledgedAt) { this.acknowledgedAt = acknowledgedAt; }
    public Long getHandledBy() { return handledBy; }
    public void setHandledBy(Long handledBy) { this.handledBy = handledBy; }
    public LocalDateTime getHandledAt() { return handledAt; }
    public void setHandledAt(LocalDateTime handledAt) { this.handledAt = handledAt; }
    public String getHandlingResult() { return handlingResult; }
    public void setHandlingResult(String handlingResult) { this.handlingResult = handlingResult; }
    public Long getRelatedRequestId() { return relatedRequestId; }
    public void setRelatedRequestId(Long relatedRequestId) { this.relatedRequestId = relatedRequestId; }
    public LocalDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(LocalDateTime closedAt) { this.closedAt = closedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
