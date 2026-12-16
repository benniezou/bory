package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 入库明细（表 gad_stock_inbound_line）。
 *
 * <p>{@code uk_gad_stock_inbound_receipt_line(receipt_line_id)} 是重复入库的最后一道闸：
 * 一条验收明细只能被一条入库明细引用（02.1.7 §6.2 K3 / PR-STK-004），
 * 未过账草稿的额度不单独建占用表（C-219 未落），改数量只能整单作废重建。
 *
 * <p>行级数量严格二值：过账即整行入满，不存在「行部分过账」（02.5.3.2.5 C-222 / 02.3.2）。
 *
 * <p>表无 company_id / del_flag：租户隔离经主表 gad_stock_inbound 关联。
 */
@TableName("gad_stock_inbound_line")
public class StockInboundLine implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("inbound_id")
    private Long inboundId;

    @TableField("receipt_line_id")
    private Long receiptLineId;

    @TableField("request_line_id")
    private Long requestLineId;

    @TableField("stock_unit_code")
    private String stockUnitCode;

    @TableField("conversion_factor")
    private BigDecimal conversionFactor;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("inbound_qty")
    private BigDecimal inboundQty;

    @TableField("unit_code")
    private String unitCode;

    @TableField("unit_cost")
    private BigDecimal unitCost;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getInboundId() { return inboundId; }
    public void setInboundId(Long inboundId) { this.inboundId = inboundId; }
    public Long getReceiptLineId() { return receiptLineId; }
    public void setReceiptLineId(Long receiptLineId) { this.receiptLineId = receiptLineId; }
    public Long getRequestLineId() { return requestLineId; }
    public void setRequestLineId(Long requestLineId) { this.requestLineId = requestLineId; }
    public String getStockUnitCode() { return stockUnitCode; }
    public void setStockUnitCode(String stockUnitCode) { this.stockUnitCode = stockUnitCode; }
    public BigDecimal getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(BigDecimal conversionFactor) { this.conversionFactor = conversionFactor; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public BigDecimal getInboundQty() { return inboundQty; }
    public void setInboundQty(BigDecimal inboundQty) { this.inboundQty = inboundQty; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
