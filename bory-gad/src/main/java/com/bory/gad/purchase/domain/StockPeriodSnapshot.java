package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 行政库存月结余额快照（表 gad_stock_period_snapshot）。 */
@TableName("gad_stock_period_snapshot")
public class StockPeriodSnapshot implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("close_id")
    private Long closeId;

    @TableField("company_id")
    private Long companyId;

    @TableField("period_code")
    private String periodCode;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("unit_code")
    private String unitCode;

    @TableField("opening_qty")
    private BigDecimal openingQty;

    @TableField("inbound_qty")
    private BigDecimal inboundQty;

    @TableField("return_qty")
    private BigDecimal returnQty;

    @TableField("issue_qty")
    private BigDecimal issueQty;

    @TableField("transfer_in_qty")
    private BigDecimal transferInQty;

    @TableField("transfer_out_qty")
    private BigDecimal transferOutQty;

    @TableField("scrap_qty")
    private BigDecimal scrapQty;

    @TableField("adjustment_qty")
    private BigDecimal adjustmentQty;

    @TableField("closing_qty")
    private BigDecimal closingQty;

    @TableField("unit_cost")
    private BigDecimal unitCost;

    @TableField("closing_amount")
    private BigDecimal closingAmount;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCloseId() { return closeId; }
    public void setCloseId(Long closeId) { this.closeId = closeId; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getPeriodCode() { return periodCode; }
    public void setPeriodCode(String periodCode) { this.periodCode = periodCode; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getOpeningQty() { return openingQty; }
    public void setOpeningQty(BigDecimal openingQty) { this.openingQty = openingQty; }
    public BigDecimal getInboundQty() { return inboundQty; }
    public void setInboundQty(BigDecimal inboundQty) { this.inboundQty = inboundQty; }
    public BigDecimal getReturnQty() { return returnQty; }
    public void setReturnQty(BigDecimal returnQty) { this.returnQty = returnQty; }
    public BigDecimal getIssueQty() { return issueQty; }
    public void setIssueQty(BigDecimal issueQty) { this.issueQty = issueQty; }
    public BigDecimal getTransferInQty() { return transferInQty; }
    public void setTransferInQty(BigDecimal transferInQty) { this.transferInQty = transferInQty; }
    public BigDecimal getTransferOutQty() { return transferOutQty; }
    public void setTransferOutQty(BigDecimal transferOutQty) { this.transferOutQty = transferOutQty; }
    public BigDecimal getScrapQty() { return scrapQty; }
    public void setScrapQty(BigDecimal scrapQty) { this.scrapQty = scrapQty; }
    public BigDecimal getAdjustmentQty() { return adjustmentQty; }
    public void setAdjustmentQty(BigDecimal adjustmentQty) { this.adjustmentQty = adjustmentQty; }
    public BigDecimal getClosingQty() { return closingQty; }
    public void setClosingQty(BigDecimal closingQty) { this.closingQty = closingQty; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getClosingAmount() { return closingAmount; }
    public void setClosingAmount(BigDecimal closingAmount) { this.closingAmount = closingAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
