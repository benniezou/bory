package com.bory.material.domain.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * BOM 多级展开/毛需求试算查询入参
 *
 * @author bory
 * @date 2026-11-29
 */
public class MaterialBomExpandQueryDTO
{
    /** 成品物料ID */
    @NotNull(message = "成品料号不能为空")
    private Long materialId;

    /** BOM类型，缺省制造BOM */
    @NotBlank(message = "BOM类型不能为空")
    private String bomType = "1";

    /** 计划生产数量，缺省 1 */
    @DecimalMin(value = "0.000001", message = "生产数量必须大于0")
    private BigDecimal targetQty = BigDecimal.ONE;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public String getBomType() { return bomType; }
    public void setBomType(String bomType) { this.bomType = bomType; }

    public BigDecimal getTargetQty() { return targetQty; }
    public void setTargetQty(BigDecimal targetQty) { this.targetQty = targetQty; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("materialId", getMaterialId())
                .append("bomType", getBomType())
                .append("targetQty", getTargetQty())
                .toString();
    }
}
