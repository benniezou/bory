package com.bory.inventory.domain;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 盘点单明细，对应数据库表 inv_count_item
 * <p>
 * 每行对应一条 inv_balance 结存（balance_id），book_qty/unit_cost 为创建时的账面快照。
 * diff_qty 是数据库生成列（actual_qty - book_qty），只读，写入策略恒为 NEVER。
 * </p>
 *
 * @author bory
 * @date 2026-11-30
 */
@TableName("inv_count_item")
public class InventoryCountItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 盘点单主ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long countId;

    /** 行号 */
    private Integer lineNo;

    /** 账面库存余额ID（inv_balance.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long balanceId;

    /** 物料ID（material.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 物料编码快照 */
    private String materialCode;

    /** 物料名称快照 */
    private String materialName;

    /** 规格型号快照 */
    private String specModel;

    /** 基本计量单位ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseUnitId;

    /** 基本单位名称快照 */
    private String baseUom;

    /** 仓库ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long warehouseSiteId;

    /** 库区ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long zoneSiteId;

    /** 库位ID（site.id） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long locationSiteId;

    /** 库位编码快照 */
    private String locationCode;

    /** 批次号 */
    private String lotNo;

    /** 库存状态：字典 erp_inv_stock_status */
    private String stockStatus;

    /** 账面冻结快照数量 */
    private BigDecimal bookQty;

    /** 实盘录入数量（未盘为空） */
    private BigDecimal actualQty;

    /** 盈亏差异（生成列 actual_qty - book_qty，正盈负亏，只读） */
    @TableField(value = "diff_qty", insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private BigDecimal diffQty;

    /** 账面成本单价快照 */
    private BigDecimal unitCost;

    /** 盘点人 */
    private String counterName;

    /** 删除标志（0存在 2删除） */
    @TableLogic
    private String delFlag;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCountId() { return countId; }
    public void setCountId(Long countId) { this.countId = countId; }

    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }

    public Long getBalanceId() { return balanceId; }
    public void setBalanceId(Long balanceId) { this.balanceId = balanceId; }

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

    public Long getWarehouseSiteId() { return warehouseSiteId; }
    public void setWarehouseSiteId(Long warehouseSiteId) { this.warehouseSiteId = warehouseSiteId; }

    public Long getZoneSiteId() { return zoneSiteId; }
    public void setZoneSiteId(Long zoneSiteId) { this.zoneSiteId = zoneSiteId; }

    public Long getLocationSiteId() { return locationSiteId; }
    public void setLocationSiteId(Long locationSiteId) { this.locationSiteId = locationSiteId; }

    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }

    public String getLotNo() { return lotNo; }
    public void setLotNo(String lotNo) { this.lotNo = lotNo; }

    public String getStockStatus() { return stockStatus; }
    public void setStockStatus(String stockStatus) { this.stockStatus = stockStatus; }

    public BigDecimal getBookQty() { return bookQty; }
    public void setBookQty(BigDecimal bookQty) { this.bookQty = bookQty; }

    public BigDecimal getActualQty() { return actualQty; }
    public void setActualQty(BigDecimal actualQty) { this.actualQty = actualQty; }

    public BigDecimal getDiffQty() { return diffQty; }
    public void setDiffQty(BigDecimal diffQty) { this.diffQty = diffQty; }

    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }

    public String getCounterName() { return counterName; }
    public void setCounterName(String counterName) { this.counterName = counterName; }

    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
}
