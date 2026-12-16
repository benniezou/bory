package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * BOM 展开行（MRP 引擎内部使用）：一行 = 某父件默认已发布 BOM 的一个子件。
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpBomItemRowVO
{
    /** 命中的BOM ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bomId;

    /** 父件物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentMaterialId;

    /** BOM 基数（母件数量） */
    private BigDecimal baseQty;

    /** 子件物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long childMaterialId;

    /** 单耗分子 */
    private BigDecimal numeratorQty;

    /** 单耗分母 */
    private BigDecimal denominatorQty;

    /** 损耗率（百分比） */
    private BigDecimal scrapRate;

    /** 供应方式：字典 erp_bom_supply_type（1正常领料 2倒冲 3虚拟件展开 4客供） */
    private String supplyType;

    public Long getBomId() { return bomId; }
    public void setBomId(Long bomId) { this.bomId = bomId; }

    public Long getParentMaterialId() { return parentMaterialId; }
    public void setParentMaterialId(Long parentMaterialId) { this.parentMaterialId = parentMaterialId; }

    public BigDecimal getBaseQty() { return baseQty; }
    public void setBaseQty(BigDecimal baseQty) { this.baseQty = baseQty; }

    public Long getChildMaterialId() { return childMaterialId; }
    public void setChildMaterialId(Long childMaterialId) { this.childMaterialId = childMaterialId; }

    public BigDecimal getNumeratorQty() { return numeratorQty; }
    public void setNumeratorQty(BigDecimal numeratorQty) { this.numeratorQty = numeratorQty; }

    public BigDecimal getDenominatorQty() { return denominatorQty; }
    public void setDenominatorQty(BigDecimal denominatorQty) { this.denominatorQty = denominatorQty; }

    public BigDecimal getScrapRate() { return scrapRate; }
    public void setScrapRate(BigDecimal scrapRate) { this.scrapRate = scrapRate; }

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }
}
