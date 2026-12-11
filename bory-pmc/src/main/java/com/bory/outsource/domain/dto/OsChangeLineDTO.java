package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 订单变更的单行数据：变更单审批通过后按本结构回写明细与用料。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsChangeLineDTO
{
    /** 订单明细行ID */
    @NotNull(message = "变更行必须指定订单明细行ID")
    private Long orderDetailId;

    /** 变更后计划数量（不得低于已收货量） */
    @NotNull(message = "变更后计划数量不能为空")
    @DecimalMin(value = "0", inclusive = false, message = "变更后计划数量必须大于 0")
    private BigDecimal planQty;

    /** 变更后含税单价（不得为负） */
    @NotNull(message = "变更后单价不能为空")
    @DecimalMin(value = "0", message = "变更后单价不能为负")
    private BigDecimal unitPrice;

    /** 变更后期望交付日期 */
    private LocalDate expectedDate;

    /** 用料行调整：按 id 定位既有用料行，只改 perQty/lossRate，计划用量随明细计划量重算 */
    private List<OsOrderMaterialSaveDTO> materials;

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public BigDecimal getPlanQty()
    {
        return planQty;
    }

    public void setPlanQty(BigDecimal planQty)
    {
        this.planQty = planQty;
    }

    public BigDecimal getUnitPrice()
    {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice)
    {
        this.unitPrice = unitPrice;
    }

    public LocalDate getExpectedDate()
    {
        return expectedDate;
    }

    public void setExpectedDate(LocalDate expectedDate)
    {
        this.expectedDate = expectedDate;
    }

    public List<OsOrderMaterialSaveDTO> getMaterials()
    {
        return materials;
    }

    public void setMaterials(List<OsOrderMaterialSaveDTO> materials)
    {
        this.materials = materials;
    }
}
