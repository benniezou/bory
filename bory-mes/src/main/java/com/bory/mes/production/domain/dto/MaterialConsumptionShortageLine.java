package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;

/**
 * 物料消耗缺料行：窗口内该工单该物料应耗 − 累计实发（&gt; 0 才出行）。
 * <p>
 * 按 production_order_material 行口径聚合，缺料数量 = required − issued + returned
 * （未领数量口径，与 ProductionOrderMaterial.unissuedQty 查询侧计算一致）。
 */
public class MaterialConsumptionShortageLine
{
    private Long materialId;

    private String materialCode;

    private String materialName;

    private String baseUom;

    /** 缺料工单数（同一物料跨工单去重计数） */
    private long shortageOrderCount;

    /** 缺料数量合计 = Σ(required − issued + returned)，仅计正差 */
    private BigDecimal shortageQty = BigDecimal.ZERO;

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public String getMaterialCode()
    {
        return materialCode;
    }

    public void setMaterialCode(String materialCode)
    {
        this.materialCode = materialCode;
    }

    public String getMaterialName()
    {
        return materialName;
    }

    public void setMaterialName(String materialName)
    {
        this.materialName = materialName;
    }

    public String getBaseUom()
    {
        return baseUom;
    }

    public void setBaseUom(String baseUom)
    {
        this.baseUom = baseUom;
    }

    public long getShortageOrderCount()
    {
        return shortageOrderCount;
    }

    public void setShortageOrderCount(long shortageOrderCount)
    {
        this.shortageOrderCount = shortageOrderCount;
    }

    public BigDecimal getShortageQty()
    {
        return shortageQty;
    }

    public void setShortageQty(BigDecimal shortageQty)
    {
        this.shortageQty = shortageQty;
    }
}
