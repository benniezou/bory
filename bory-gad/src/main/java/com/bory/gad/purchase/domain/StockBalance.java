package com.bory.gad.purchase.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 行政库存余额（表 gad_stock_balance，维度唯一键 company/item/location/lot）。
 *
 * <p>可用量口径（02.1.7 冻结）：{@code available_qty = on_hand_qty - reserved_qty - frozen_qty}；
 * 待检/损坏的隔离量在 {@code frozen_qty} 内占用，不新增库存状态枚举。
 *
 * <p>跨切片写（领用扣减 / 退库回补）一律走 Mapper 的裸 SQL 条件更新并带 company_id 谓词，
 * 本实体只用于读取与展示；{@code @Version} 保障 MP 通用更新的版本语义。
 */
@TableName("gad_stock_balance")
public class StockBalance implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("company_id")
    private Long companyId;

    @TableField("item_id")
    private Long itemId;

    @TableField("location_id")
    private Long locationId;

    @TableField("lot_no")
    private String lotNo;

    @TableField("unit_code")
    private String unitCode;

    @TableField("on_hand_qty")
    private BigDecimal onHandQty;

    @TableField("reserved_qty")
    private BigDecimal reservedQty;

    @TableField("frozen_qty")
    private BigDecimal frozenQty;

    @TableField("available_qty")
    private BigDecimal availableQty;

    @TableField("average_unit_cost")
    private BigDecimal averageUnitCost;

    @TableField("inventory_amount")
    private BigDecimal inventoryAmount;

    @Version
    @TableField("version_no")
    private Long versionNo;

    @TableField("last_transaction_at")
    private LocalDateTime lastTransactionAt;

    @TableField("updated_at")
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getItemId() { return itemId; }
    public void setItemId(Long itemId) { this.itemId = itemId; }
    public Long getLocationId() { return locationId; }
    public void setLocationId(Long locationId) { this.locationId = locationId; }
    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getOnHandQty() { return onHandQty; }
    public void setOnHandQty(BigDecimal onHandQty) { this.onHandQty = onHandQty; }
    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }
    public BigDecimal getFrozenQty() { return frozenQty; }
    public void setFrozenQty(BigDecimal frozenQty) { this.frozenQty = frozenQty; }
    public BigDecimal getAvailableQty() { return availableQty; }
    public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }
    public BigDecimal getAverageUnitCost() { return averageUnitCost; }
    public void setAverageUnitCost(BigDecimal averageUnitCost) { this.averageUnitCost = averageUnitCost; }
    public BigDecimal getInventoryAmount() { return inventoryAmount; }
    public void setInventoryAmount(BigDecimal inventoryAmount) { this.inventoryAmount = inventoryAmount; }
    public Long getVersionNo() { return versionNo; }
    public void setVersionNo(Long versionNo) { this.versionNo = versionNo; }
    public LocalDateTime getLastTransactionAt() { return lastTransactionAt; }
    public void setLastTransactionAt(LocalDateTime lastTransactionAt) { this.lastTransactionAt = lastTransactionAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
