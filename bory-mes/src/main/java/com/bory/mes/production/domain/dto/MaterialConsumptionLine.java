package com.bory.mes.production.domain.dto;

import java.math.BigDecimal;

/**
 * 物料消耗口径的物料维度行（BORY-12-0182 首批指标三）。
 * <p>
 * 应耗 = Σrequired_qty − Σreturned_qty（需求扣除退料），实耗 = Σissued_qty（领料过账回写）。
 * 差额 = 实耗 − 应耗；应耗为 0 的物料消耗率返回 null，不谎报。
 */
public class MaterialConsumptionLine
{
    private Long materialId;

    private String materialCode;

    private String materialName;

    /** 基本单位快照（production_order_material.base_uom） */
    private String baseUom;

    /** 参与聚合的用料行数（del_flag='0' 且关联未删除工单） */
    private long lineCount;

    /** 需求数量合计 */
    private BigDecimal requiredQty = BigDecimal.ZERO;

    /** 退料数量合计 */
    private BigDecimal returnedQty = BigDecimal.ZERO;

    /** 实发（领料）数量合计 */
    private BigDecimal issuedQty = BigDecimal.ZERO;

    /** 应耗 = 需求 − 退料 */
    private BigDecimal expectedQty = BigDecimal.ZERO;

    /** 差额 = 实发 − 应耗（正数超耗、负数欠耗） */
    private BigDecimal varianceQty = BigDecimal.ZERO;

    /** 消耗率（实发/应耗，0-100）；应耗 0 时 null */
    private BigDecimal consumptionRate;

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

    public long getLineCount()
    {
        return lineCount;
    }

    public void setLineCount(long lineCount)
    {
        this.lineCount = lineCount;
    }

    public BigDecimal getRequiredQty()
    {
        return requiredQty;
    }

    public void setRequiredQty(BigDecimal requiredQty)
    {
        this.requiredQty = requiredQty;
    }

    public BigDecimal getReturnedQty()
    {
        return returnedQty;
    }

    public void setReturnedQty(BigDecimal returnedQty)
    {
        this.returnedQty = returnedQty;
    }

    public BigDecimal getIssuedQty()
    {
        return issuedQty;
    }

    public void setIssuedQty(BigDecimal issuedQty)
    {
        this.issuedQty = issuedQty;
    }

    public BigDecimal getExpectedQty()
    {
        return expectedQty;
    }

    public void setExpectedQty(BigDecimal expectedQty)
    {
        this.expectedQty = expectedQty;
    }

    public BigDecimal getVarianceQty()
    {
        return varianceQty;
    }

    public void setVarianceQty(BigDecimal varianceQty)
    {
        this.varianceQty = varianceQty;
    }

    public BigDecimal getConsumptionRate()
    {
        return consumptionRate;
    }

    public void setConsumptionRate(BigDecimal consumptionRate)
    {
        this.consumptionRate = consumptionRate;
    }
}
