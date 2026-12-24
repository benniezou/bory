package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 物料维度数量汇总（MRP 运算扣减已占用建议量、工单有效预占量时使用）
 *
 * @author bory
 * @date 2026-12-01
 */
public class MaterialQtySumVO
{
    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 汇总数量 */
    private BigDecimal qty;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
}
