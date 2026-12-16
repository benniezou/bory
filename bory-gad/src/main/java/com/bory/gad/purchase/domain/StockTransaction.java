package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政库存流水（表 gad_stock_transaction，只追加，永久保留）。
 *
 * <p>每次库存生效动作每明细行一条流水；{@code idempotency_key} 在 (company_id) 维度唯一
 * （uk_gad_stock_transaction_idempotency），防并发重复过账。
 */
@TableName("gad_stock_transaction")
public class StockTransaction implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String TYPE_ISSUE = "ISSUE";

    public static final String TYPE_RETURN = "RETURN";

    public static final String TYPE_INBOUND = "INBOUND";

    public static final String TYPE_TRANSFER_IN = "TRANSFER_IN";

    public static final String TYPE_TRANSFER_OUT = "TRANSFER_OUT";

    public static final String TYPE_COUNT_GAIN = "COUNT_GAIN";

    public static final String TYPE_COUNT_LOSS = "COUNT_LOSS";

    public static final String TYPE_SCRAP = "SCRAP";

    public static final String TYPE_REVERSAL = "REVERSAL";

    public static final String TYPE_ADJUSTMENT = "ADJUSTMENT";

    public static final String DIRECTION_IN = "IN";

    public static final String DIRECTION_OUT = "OUT";

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("transaction_no")
    private String transactionNo;

    /** INBOUND/ISSUE/RETURN/TRANSFER_IN/TRANSFER_OUT/COUNT_GAIN/COUNT_LOSS/SCRAP/REVERSAL/ADJUSTMENT */
    @TableField("transaction_type")
    private String transactionType;

    @TableField("business_type")
    private String businessType;

    @TableField("business_id")
    private Long businessId;

    @TableField("business_line_id")
    private Long businessLineId;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    /** IN/OUT */
    @TableField("direction")
    private String direction;

    /** 变动数量，恒为正数，方向由 direction 表达 */
    @TableField("quantity")
    private BigDecimal quantity;

    @TableField("unit_code")
    private String unitCode;

    @TableField("unit_cost")
    private BigDecimal unitCost;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("balance_before")
    private BigDecimal balanceBefore;

    @TableField("balance_after")
    private BigDecimal balanceAfter;

    @TableField("reversal_of_id")
    private Long reversalOfId;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("transaction_at")
    private LocalDateTime transactionAt;

    @TableField("operator_id")
    private Long operatorId;

    @TableField("created_at")
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public String getTransactionNo() { return transactionNo; }
    public void setTransactionNo(String transactionNo) { this.transactionNo = transactionNo; }
    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }
    public String getBusinessType() { return businessType; }
    public void setBusinessType(String businessType) { this.businessType = businessType; }
    public Long getBusinessId() { return businessId; }
    public void setBusinessId(Long businessId) { this.businessId = businessId; }
    public Long getBusinessLineId() { return businessLineId; }
    public void setBusinessLineId(Long businessLineId) { this.businessLineId = businessLineId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getBalanceBefore() { return balanceBefore; }
    public void setBalanceBefore(BigDecimal balanceBefore) { this.balanceBefore = balanceBefore; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(BigDecimal balanceAfter) { this.balanceAfter = balanceAfter; }
    public Long getReversalOfId() { return reversalOfId; }
    public void setReversalOfId(Long reversalOfId) { this.reversalOfId = reversalOfId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public LocalDateTime getTransactionAt() { return transactionAt; }
    public void setTransactionAt(LocalDateTime transactionAt) { this.transactionAt = transactionAt; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
