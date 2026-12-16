package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * MRP 批次对比行：同一物料在两个运算批次间的需求/建议数量差异。
 * <p>
 * 物料维度由 mrp_requirement 驱动，并合并采购建议与生产建议：
 * shortageQty = 采购建议缺口 + 生产建议净需求；delta* 为 B 减 A，
 * changeType 由 Service 依据 delta 判定（ADDED/REMOVED/CHANGED/UNCHANGED）。
 * </p>
 *
 * @author bory
 * @date 2026-12-03
 */
public class MrpCompareRowVO
{
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String baseUom;

    /** 批次A：毛需求 */
    private BigDecimal aGrossQty;
    /** 批次A：净需求 */
    private BigDecimal aNetQty;
    /** 批次A：采购建议量 */
    private BigDecimal aPurchaseQty;
    /** 批次A：生产建议量 */
    private BigDecimal aProductionQty;
    /** 批次A：总缺口（采购+生产） */
    private BigDecimal aShortageQty;

    /** 批次B：毛需求 */
    private BigDecimal bGrossQty;
    /** 批次B：净需求 */
    private BigDecimal bNetQty;
    /** 批次B：采购建议量 */
    private BigDecimal bPurchaseQty;
    /** 批次B：生产建议量 */
    private BigDecimal bProductionQty;
    /** 批次B：总缺口（采购+生产） */
    private BigDecimal bShortageQty;

    /** 净需求变化（B−A） */
    private BigDecimal deltaNetQty;
    /** 采购建议变化（B−A） */
    private BigDecimal deltaPurchaseQty;
    /** 生产建议变化（B−A） */
    private BigDecimal deltaProductionQty;
    /** 总缺口变化（B−A） */
    private BigDecimal deltaShortageQty;

    /** 变化类型：ADDED 新增 / REMOVED 消失 / CHANGED 变化 / UNCHANGED 不变 */
    private String changeType;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getBaseUom() { return baseUom; }
    public void setBaseUom(String baseUom) { this.baseUom = baseUom; }

    public BigDecimal getAGrossQty() { return aGrossQty; }
    public void setAGrossQty(BigDecimal aGrossQty) { this.aGrossQty = aGrossQty; }

    public BigDecimal getANetQty() { return aNetQty; }
    public void setANetQty(BigDecimal aNetQty) { this.aNetQty = aNetQty; }

    public BigDecimal getAPurchaseQty() { return aPurchaseQty; }
    public void setAPurchaseQty(BigDecimal aPurchaseQty) { this.aPurchaseQty = aPurchaseQty; }

    public BigDecimal getAProductionQty() { return aProductionQty; }
    public void setAProductionQty(BigDecimal aProductionQty) { this.aProductionQty = aProductionQty; }

    public BigDecimal getAShortageQty() { return aShortageQty; }
    public void setAShortageQty(BigDecimal aShortageQty) { this.aShortageQty = aShortageQty; }

    public BigDecimal getBGrossQty() { return bGrossQty; }
    public void setBGrossQty(BigDecimal bGrossQty) { this.bGrossQty = bGrossQty; }

    public BigDecimal getBNetQty() { return bNetQty; }
    public void setBNetQty(BigDecimal bNetQty) { this.bNetQty = bNetQty; }

    public BigDecimal getBPurchaseQty() { return bPurchaseQty; }
    public void setBPurchaseQty(BigDecimal bPurchaseQty) { this.bPurchaseQty = bPurchaseQty; }

    public BigDecimal getBProductionQty() { return bProductionQty; }
    public void setBProductionQty(BigDecimal bProductionQty) { this.bProductionQty = bProductionQty; }

    public BigDecimal getBShortageQty() { return bShortageQty; }
    public void setBShortageQty(BigDecimal bShortageQty) { this.bShortageQty = bShortageQty; }

    public BigDecimal getDeltaNetQty() { return deltaNetQty; }
    public void setDeltaNetQty(BigDecimal deltaNetQty) { this.deltaNetQty = deltaNetQty; }

    public BigDecimal getDeltaPurchaseQty() { return deltaPurchaseQty; }
    public void setDeltaPurchaseQty(BigDecimal deltaPurchaseQty) { this.deltaPurchaseQty = deltaPurchaseQty; }

    public BigDecimal getDeltaProductionQty() { return deltaProductionQty; }
    public void setDeltaProductionQty(BigDecimal deltaProductionQty) { this.deltaProductionQty = deltaProductionQty; }

    public BigDecimal getDeltaShortageQty() { return deltaShortageQty; }
    public void setDeltaShortageQty(BigDecimal deltaShortageQty) { this.deltaShortageQty = deltaShortageQty; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }
}
