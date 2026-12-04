package com.bory.material.domain.vo;

import java.math.BigDecimal;

import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 毛需求汇总行视图
 * <p>
 * 按子件物料ID累加（虚拟件穿透后只统计最底层实际领料物料），单位与供应方式取首次出现行。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialBomRequirementSummaryVO
{
    /** 物料ID */
    private Long materialId;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 规格型号 */
    private String specModel;

    /** 发料计量单位ID */
    private Long unitId;

    /** 发料计量单位名称 */
    private String unitName;

    /** 供应方式 */
    private String supplyType;

    /** 汇总毛需求总量 */
    private BigDecimal grossQty;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getMaterialCode() { return materialCode; }
    public void setMaterialCode(String materialCode) { this.materialCode = materialCode; }

    public String getMaterialName() { return materialName; }
    public void setMaterialName(String materialName) { this.materialName = materialName; }

    public String getSpecModel() { return specModel; }
    public void setSpecModel(String specModel) { this.specModel = specModel; }

    public Long getUnitId() { return unitId; }
    public void setUnitId(Long unitId) { this.unitId = unitId; }

    public String getUnitName() { return unitName; }
    public void setUnitName(String unitName) { this.unitName = unitName; }

    public String getSupplyType() { return supplyType; }
    public void setSupplyType(String supplyType) { this.supplyType = supplyType; }

    public BigDecimal getGrossQty() { return grossQty; }
    public void setGrossQty(BigDecimal grossQty) { this.grossQty = grossQty; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("materialId", getMaterialId())
                .append("materialCode", getMaterialCode())
                .append("materialName", getMaterialName())
                .append("specModel", getSpecModel())
                .append("unitId", getUnitId())
                .append("unitName", getUnitName())
                .append("supplyType", getSupplyType())
                .append("grossQty", getGrossQty())
                .toString();
    }
}
