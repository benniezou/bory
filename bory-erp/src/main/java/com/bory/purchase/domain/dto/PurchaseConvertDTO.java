package com.bory.purchase.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;

/**
 * 采购申请转采购订单入参
 * <p>
 * items 为空表示「按剩余量整单转」；传入 items 时只转指定行，数量不得超过该行剩余可转量。
 * 转单只生成草稿订单（audit_status=0），审批与收货仍走订单自己的状态机，
 * 避免申请单一键生成已生效订单绕过审批。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class PurchaseConvertDTO
{
    /** 采购申请ID */
    @NotNull(message = "采购申请ID不能为空")
    private Long prId;

    /** 供应商ID */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 约定交货日期；为空时取申请单的期望到货日期 */
    private LocalDate deliveryDate;

    /** 订单备注；为空时按申请单号自动生成 */
    private String remark;

    /** 指定转单行；为空则整单按剩余量转 */
    @Valid
    private List<Line> items;

    public Long getPrId() { return prId; }
    public void setPrId(Long prId) { this.prId = prId; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public List<Line> getItems() { return items; }
    public void setItems(List<Line> items) { this.items = items; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("prId", getPrId())
                .append("supplierId", getSupplierId())
                .append("deliveryDate", getDeliveryDate())
                .append("remark", getRemark())
                .append("items", getItems())
                .toString();
    }

    /**
     * 转单行：数量为空或小于等于 0 表示跳过该行
     */
    public static class Line
    {
        /** 采购申请明细ID */
        @NotNull(message = "转单明细ID不能为空")
        private Long prItemId;

        /** 本次转单数量 */
        @NotNull(message = "转单数量不能为空")
        @DecimalMin(value = "0.000001", message = "转单数量必须大于 0")
        private BigDecimal qty;

        public Long getPrItemId() { return prItemId; }
        public void setPrItemId(Long prItemId) { this.prItemId = prItemId; }

        public BigDecimal getQty() { return qty; }
        public void setQty(BigDecimal qty) { this.qty = qty; }

        @Override
        public String toString()
        {
            return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                    .append("prItemId", getPrItemId())
                    .append("qty", getQty())
                    .toString();
        }
    }
}
