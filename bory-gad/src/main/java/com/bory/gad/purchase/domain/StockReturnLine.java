package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政物品退库明细（表 gad_stock_return_line）。
 *
 * <p>检查结果按数量拆分：{@code returnedQty = acceptedQty + rejectedQty + 待检量}。
 * 合格量进可用库存（on_hand/available 增加），待检与损坏量不进可用库存
 * （待检走 {@code gad_stock_freeze} 的 INSPECTION_HOLD，损坏走 02.2.6 报废）。
 */
@TableName("gad_stock_return_line")
public class StockReturnLine implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 检查结论三枚举（02.2.3 §5.1），落在明细行不落单头 */
    public static final String QUALITY_GOOD = "GOOD";

    public static final String QUALITY_DAMAGED = "DAMAGED";

    public static final String QUALITY_OPENED = "OPENED";

    public static final String QUALITY_OTHER = "OTHER";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("return_id")
    private Long returnId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("issue_line_id")
    private Long issueLineId;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("unit_code")
    private String unitCode;

    @TableField("returned_qty")
    private BigDecimal returnedQty;

    @TableField("accepted_qty")
    private BigDecimal acceptedQty;

    @TableField("rejected_qty")
    private BigDecimal rejectedQty;

    /** GOOD/DAMAGED/OPENED/OTHER */
    @TableField("quality_condition")
    private String qualityCondition;

    @TableField("remark")
    private String remark;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReturnId() { return returnId; }
    public void setReturnId(Long returnId) { this.returnId = returnId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getIssueLineId() { return issueLineId; }
    public void setIssueLineId(Long issueLineId) { this.issueLineId = issueLineId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getReturnedQty() { return returnedQty; }
    public void setReturnedQty(BigDecimal returnedQty) { this.returnedQty = returnedQty; }
    public BigDecimal getAcceptedQty() { return acceptedQty; }
    public void setAcceptedQty(BigDecimal acceptedQty) { this.acceptedQty = acceptedQty; }
    public BigDecimal getRejectedQty() { return rejectedQty; }
    public void setRejectedQty(BigDecimal rejectedQty) { this.rejectedQty = rejectedQty; }
    public String getQualityCondition() { return qualityCondition; }
    public void setQualityCondition(String qualityCondition) { this.qualityCondition = qualityCondition; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
