package com.bory.inventory.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 调拨单明细，对应数据库表 inv_transfer_item
 * <p>
 * 调出与调入库位均必填，同仓移库时仅库区/库位不同。
 * unit_cost 由过账服务按调出余额移动加权价回填，调入余额沿用同一成本。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_transfer_item")
public class InventoryTransferItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 调拨单主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long transferId;

    /** 行号 */
    private Integer lineNo;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID（字典 erp_material_unit） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 调拨数量（基本单位） */
    private BigDecimal transferQty;

    /** 批次号 */
    private String lotNo;

    /** 库存状态：字典 erp_inv_stock_status */
    private String stockStatus;

    /** 调出库区ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fromZoneSiteId;

    /** 调出库位ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long fromLocationSiteId;

    /** 调入库区ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long toZoneSiteId;

    /** 调入库位ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long toLocationSiteId;

    /** 调拨记账成本单价（按调出余额取） */
    private BigDecimal unitCost;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getTransferId() { return transferId; }
    public void setTransferId(Long transferId) { this.transferId = transferId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(Long baseUnitId) { this.baseUnitId = baseUnitId; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getTransferQty() { return transferQty; }
    public void setTransferQty(BigDecimal transferQty) { this.transferQty = transferQty; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public Long getFromZoneSiteId() { return fromZoneSiteId; }
    public void setFromZoneSiteId(Long fromZoneSiteId) { this.fromZoneSiteId = fromZoneSiteId; }

    public Long getFromLocationSiteId() { return fromLocationSiteId; }
    public void setFromLocationSiteId(Long fromLocationSiteId) { this.fromLocationSiteId = fromLocationSiteId; }

    public Long getToZoneSiteId() { return toZoneSiteId; }
    public void setToZoneSiteId(Long toZoneSiteId) { this.toZoneSiteId = toZoneSiteId; }

    public Long getToLocationSiteId() { return toLocationSiteId; }
    public void setToLocationSiteId(Long toLocationSiteId) { this.toLocationSiteId = toLocationSiteId; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
