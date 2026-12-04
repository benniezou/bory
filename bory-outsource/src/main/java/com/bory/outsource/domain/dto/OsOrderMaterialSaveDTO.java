package com.bory.outsource.domain.dto;

import java.math.BigDecimal;

/**
 * 委外订单用料行保存入参。
 * <p>计划用量 = 明细计划量 × 单件用量 × (1 + 损耗率)，由服务端重算；</p>
 * <p>SUPPLIER 行（客供料）的已发/已耗固定为 0，不参与发料与三清账平。</p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsOrderMaterialSaveDTO
{
    /** 用料行ID：仅变更审批按 ID 定位既有行时使用，保存草稿时忽略 */
    private Long id;

    /** 行号：空则按顺序生成 */
    private Integer lineNo;

    /** 供料方式：COMPANY（本厂供料）/SUPPLIER（客供料） */
    private String supplyMode;

    /** 物料ID */
    private Long materialId;

    /** 单件用量，空默认 1 */
    private BigDecimal perQty;

    /** 损耗率，空默认 0 */
    private BigDecimal lossRate;

    /** 单位成本，空默认 0 */
    private BigDecimal unitCost;

    /** 备注 */
    private String remark;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public String getSupplyMode()
    {
        return supplyMode;
    }

    public void setSupplyMode(String supplyMode)
    {
        this.supplyMode = supplyMode;
    }

    public Long getMaterialId()
    {
        return materialId;
    }

    public void setMaterialId(Long materialId)
    {
        this.materialId = materialId;
    }

    public BigDecimal getPerQty()
    {
        return perQty;
    }

    public void setPerQty(BigDecimal perQty)
    {
        this.perQty = perQty;
    }

    public BigDecimal getLossRate()
    {
        return lossRate;
    }

    public void setLossRate(BigDecimal lossRate)
    {
        this.lossRate = lossRate;
    }

    public BigDecimal getUnitCost()
    {
        return unitCost;
    }

    public void setUnitCost(BigDecimal unitCost)
    {
        this.unitCost = unitCost;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
