package com.bory.purchase.domain.vo;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 选商试算请求
 * <p>
 * 给一个物料、需求数量和期望到货日，返回各合格供应商在当前日期下的可取价格、
 * 圆整后的建议采购量、预计金额与交期风险，用于采购员横向比价后下单。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class SourcingRequest
{
    /** 物料ID */
    @NotNull(message = "物料不能为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long materialId;

    /** 需求数量（采购单位） */
    @NotNull(message = "需求数量不能为空")
    @DecimalMin(value = "0.000001", message = "需求数量必须大于 0")
    private BigDecimal demandQty;

    /** 期望到货日期，为空时按今天起算交期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedDate;

    public Long getMaterialId() { return materialId; }
    public void setMaterialId(Long materialId) { this.materialId = materialId; }

    public BigDecimal getDemandQty() { return demandQty; }
    public void setDemandQty(BigDecimal demandQty) { this.demandQty = demandQty; }

    public LocalDate getExpectedDate() { return expectedDate; }
    public void setExpectedDate(LocalDate expectedDate) { this.expectedDate = expectedDate; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("materialId", getMaterialId())
                .append("demandQty", getDemandQty())
                .append("expectedDate", getExpectedDate())
                .toString();
    }
}
