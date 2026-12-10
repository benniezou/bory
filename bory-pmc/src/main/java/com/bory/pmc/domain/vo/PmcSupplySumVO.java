package com.bory.pmc.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * PMC 供应来源汇总行（跨模块只读查询的统一返回形状）
 * <p>
 * 与 bory-production 的 MrpSupplySumVO 同形但独立定义：PMC 的供应口径比 MRP 多一类委外，
 * 且 MPS 要把「全部未结案工单剩余产出」计入，两边取值条件不同，共用一个 VO 会让差异被隐藏。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class PmcSupplySumVO
{
    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 汇总数量 */
    private BigDecimal qty;

    /** 最早可用日期（可空：来源未填交期时按无日期供应处理） */
    private LocalDate availableDate;

    /** 参与汇总的源行数，仅用于文案展示 */
    private Integer sourceCount;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }

    public LocalDate getAvailableDate() { return availableDate; }
    public void setAvailableDate(LocalDate availableDate) { this.availableDate = availableDate; }

    public Integer getSourceCount() { return sourceCount; }
    public void setSourceCount(Integer sourceCount) { this.sourceCount = sourceCount; }
}
