package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 行政库存盘点明细（表 gad_stock_count_line）。 */
@TableName("gad_stock_count_line")
public class StockCountLine implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String LINE_PENDING = "PENDING";

    public static final String LINE_COUNTED = "COUNTED";

    public static final String LINE_RECOUNTED = "RECOUNTED";

    public static final String LINE_CONFIRMED = "CONFIRMED";

    public static final String LINE_POSTED = "POSTED";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("count_id")
    private Long countId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("unit_code")
    private String unitCode;

    @TableField("book_qty")
    private BigDecimal bookQty;

    @TableField("counted_qty")
    private BigDecimal countedQty;

    @TableField("difference_qty")
    private BigDecimal differenceQty;

    @TableField("difference_reason")
    private String differenceReason;

    @TableField("counter_id")
    private Long counterId;

    @TableField("counted_at")
    private LocalDateTime countedAt;

    @TableField("recount_qty")
    private BigDecimal recountQty;

    @TableField("recounter_id")
    private Long recounterId;

    @TableField("recounted_at")
    private LocalDateTime recountedAt;

    /** PENDING/COUNTED/RECOUNTED/CONFIRMED/POSTED */
    @TableField("line_status")
    private String lineStatus;

    @TableField("created_at")
    private LocalDateTime createdAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCountId() { return countId; }
    public void setCountId(Long countId) { this.countId = countId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getBookQty() { return bookQty; }
    public void setBookQty(BigDecimal bookQty) { this.bookQty = bookQty; }
    public BigDecimal getCountedQty() { return countedQty; }
    public void setCountedQty(BigDecimal countedQty) { this.countedQty = countedQty; }
    public BigDecimal getDifferenceQty() { return differenceQty; }
    public void setDifferenceQty(BigDecimal differenceQty) { this.differenceQty = differenceQty; }
    public String getDifferenceReason() { return differenceReason; }
    public void setDifferenceReason(String differenceReason) { this.differenceReason = differenceReason; }
    public Long getCounterId() { return counterId; }
    public void setCounterId(Long counterId) { this.counterId = counterId; }
    public LocalDateTime getCountedAt() { return countedAt; }
    public void setCountedAt(LocalDateTime countedAt) { this.countedAt = countedAt; }
    public BigDecimal getRecountQty() { return recountQty; }
    public void setRecountQty(BigDecimal recountQty) { this.recountQty = recountQty; }
    public Long getRecounterId() { return recounterId; }
    public void setRecounterId(Long recounterId) { this.recounterId = recounterId; }
    public LocalDateTime getRecountedAt() { return recountedAt; }
    public void setRecountedAt(LocalDateTime recountedAt) { this.recountedAt = recountedAt; }
    public String getLineStatus() { return lineStatus; }
    public void setLineStatus(String lineStatus) { this.lineStatus = lineStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
