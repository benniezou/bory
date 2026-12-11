package com.bory.inventory.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;

/**
 * 库存预占明细，对应数据库表 inv_reservation
 * <p>
 * reserved_qty 的凭证行：预占时锁余额并累加 reserved_qty（available_qty 同步减少），
 * 出库过账按行核销 fulfilled_qty 并释放 reserved_qty，释放则整行作废。
 * 状态机：ACTIVE → PARTIAL → FULFILLED，或任意时刻 → RELEASED。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_reservation")
public class InventoryReservation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 预占单号：编码中心 STOCK_RESERVATION 发号 */
    private String reservationNo;

    /** 来源单据类型（SALES_ORDER/PRODUCTION_ORDER/MANUAL） */
    private String sourceDocType;

    /** 来源单据主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceDocId;

    /** 来源单据号快照 */
    private String sourceDocNo;

    /** 来源单据行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long sourceLineId;

    /** 关联库存余额ID（inv_balance.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long balanceId;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 库区ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 库位ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    /** 批次号 */
    private String lotNo;

    /** 库存状态：字典 erp_inv_stock_status */
    private String stockStatus;

    /** 预占数量（基本单位） */
    private BigDecimal reservedQty;

    /** 已核销出库数量 */
    private BigDecimal fulfilledQty;

    /** 预占状态：字典 erp_inv_reservation_status（ACTIVE/PARTIAL/FULFILLED/RELEASED） */
    private String status;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReservationNo() { return reservationNo; }
    public void setReservationNo(String reservationNo) { this.reservationNo = reservationNo; }

    public String getSourceDocType() { return sourceDocType; }
    public void setSourceDocType(String sourceDocType) { this.sourceDocType = sourceDocType; }

    public Long getSourceDocId() { return sourceDocId; }
    public void setSourceDocId(Long sourceDocId) { this.sourceDocId = sourceDocId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }

    public Long getBalanceId() { return balanceId; }
    public void setBalanceId(Long balanceId) { this.balanceId = balanceId; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public BigDecimal getReservedQty() { return reservedQty; }
    public void setReservedQty(BigDecimal reservedQty) { this.reservedQty = reservedQty; }

    public BigDecimal getFulfilledQty() { return fulfilledQty; }
    public void setFulfilledQty(BigDecimal fulfilledQty) { this.fulfilledQty = fulfilledQty; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
