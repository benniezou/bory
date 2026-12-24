package com.bory.inventory.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 库存变动流水，对应数据库表 inv_transaction
 * <p>
 * 只追加不修改，是库存余额的唯一审计证据。idempotent_key 以
 * 「单据类型:单据号:行ID:动作」构成唯一键，重复过账在数据库层直接被拒，
 * 与单据状态判断一起构成双层幂等保护。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_transaction")
public class InventoryTransaction extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 库存流水号 */
    private String txNo;

    /** 幂等防重键（单据类型:单据号:行ID:动作） */
    private String idempotentKey;

    /** 业务类型：字典 erp_inv_tx_type */
    private String bizType;

    /** 单据类型：PURCHASE_RECEIPT / STOCK_RECEIPT / … */
    private String docType;

    /** 业务单据主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long docId;

    /** 业务单据号 */
    private String docNo;

    /** 业务单据明细行ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long docLineId;

    /** 上游来源单据号（如采购订单号） */
    private String sourceDocNo;

    /** 库存余额ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long balanceId;

    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码 */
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

    /** 库存状态 */
    private String stockStatus;

    /** 方向：IN增加 / OUT减少 */
    private String direction;

    /** 变动前在库数量 */
    private BigDecimal beforeQty;

    /** 本次变动数量（正数） */
    private BigDecimal changeQty;

    /** 变动后在库数量 */
    private BigDecimal afterQty;

    /** 基本单位 */
    private String baseUom;

    /** 本次记账单价（移动加权成本） */
    private BigDecimal unitCost;

    /** 本次变动金额（=变动数量×记账单价） */
    private BigDecimal changeAmount;

    /** 过账操作人 */
    private String operator;

    /** 过账时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime txTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTxNo() { return txNo; }
    public void setTxNo(String txNo) { this.txNo = txNo; }

    public String getIdempotentKey() { return idempotentKey; }
    public void setIdempotentKey(String idempotentKey) { this.idempotentKey = idempotentKey; }

    public String getBizType() { return bizType; }
    public void setBizType(String bizType) { this.bizType = bizType; }

    public String getDocType() { return docType; }
    public void setDocType(String docType) { this.docType = docType; }

    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }

    public String getDocNo() { return docNo; }
    public void setDocNo(String docNo) { this.docNo = docNo; }

    public Long getDocLineId() { return docLineId; }
    public void setDocLineId(Long docLineId) { this.docLineId = docLineId; }

    public String getSourceDocNo() { return sourceDocNo; }
    public void setSourceDocNo(String sourceDocNo) { this.sourceDocNo = sourceDocNo; }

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

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }

    public BigDecimal getBeforeQty() { return beforeQty; }
    public void setBeforeQty(BigDecimal beforeQty) { this.beforeQty = beforeQty; }

    public BigDecimal getChangeQty() { return changeQty; }
    public void setChangeQty(BigDecimal changeQty) { this.changeQty = changeQty; }

    public BigDecimal getAfterQty() { return afterQty; }
    public void setAfterQty(BigDecimal afterQty) { this.afterQty = afterQty; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }

    public BigDecimal getChangeAmount() { return changeAmount; }
    public void setChangeAmount(BigDecimal changeAmount) { this.changeAmount = changeAmount; }

    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }

    public LocalDateTime getTxTime() { return txTime; }
    public void setTxTime(LocalDateTime txTime) { this.txTime = txTime; }
}
