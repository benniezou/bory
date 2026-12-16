package com.bory.mes.production.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 供应汇总行（MRP 引擎内部使用）：按物料聚合的在途 PO / 已占用建议。
 *
 * @author bory
 * @date 2026-12-01
 */
public class MrpSupplySumVO
{
    /** 物料ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 供应数量 */
    private BigDecimal qty;

    /** 可用日期（PO 取最早到货日，建议取最早需求日） */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate availableDate;

    /** 来源行数（写快照 source_no 摘要用） */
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
