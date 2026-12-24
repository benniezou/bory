package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政物品领用明细（表 gad_stock_issue_line）。
 *
 * <p>{@code returned_qty} 由退库线在退库确认时按「 issued − returned」上限做条件累加，
 * 本线创建/发放不动它。
 */
@TableName("gad_stock_issue_line")
public class StockIssueLine implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String LINE_PENDING = "PENDING";

    public static final String LINE_ISSUED = "ISSUED";

    public static final String LINE_PARTIAL = "PARTIAL";

    public static final String LINE_CLOSED = "CLOSED";

    public static final String LINE_CANCELLED = "CANCELLED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("issue_id")
    private Long issueId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("item_code_snapshot")
    private String itemCodeSnapshot;

    @TableField("item_name_snapshot")
    private String itemNameSnapshot;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("unit_code")
    private String unitCode;

    @TableField("requested_qty")
    private BigDecimal requestedQty;

    @TableField("approved_qty")
    private BigDecimal approvedQty;

    @TableField("issued_qty")
    private BigDecimal issuedQty;

    @TableField("returned_qty")
    private BigDecimal returnedQty;

    @TableField("unit_cost")
    private BigDecimal unitCost;

    /** PENDING/ISSUED/PARTIAL/CLOSED/CANCELLED */
    @TableField("line_status")
    private String lineStatus;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public String getItemCodeSnapshot() { return itemCodeSnapshot; }
    public void setItemCodeSnapshot(String itemCodeSnapshot) { this.itemCodeSnapshot = itemCodeSnapshot; }
    public String getItemNameSnapshot() { return itemNameSnapshot; }
    public void setItemNameSnapshot(String itemNameSnapshot) { this.itemNameSnapshot = itemNameSnapshot; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getRequestedQty() { return requestedQty; }
    public void setRequestedQty(BigDecimal requestedQty) { this.requestedQty = requestedQty; }
    public BigDecimal getApprovedQty() { return approvedQty; }
    public void setApprovedQty(BigDecimal approvedQty) { this.approvedQty = approvedQty; }
    public BigDecimal getIssuedQty() { return issuedQty; }
    public void setIssuedQty(BigDecimal issuedQty) { this.issuedQty = issuedQty; }
    public BigDecimal getReturnedQty() { return returnedQty; }
    public void setReturnedQty(BigDecimal returnedQty) { this.returnedQty = returnedQty; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
