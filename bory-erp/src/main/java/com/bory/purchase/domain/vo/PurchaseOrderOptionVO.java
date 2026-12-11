package com.bory.purchase.domain.vo;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonFormat;
import org.apache.commons.lang3.builder.ToStringBuilder;
import org.apache.commons.lang3.builder.ToStringStyle;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 采购订单选择器选项（收货页选单用）
 * <p>
 * 只返回「已生效且未关闭」的订单，附带供应商名称，避免页面上出现裸 ID；
 * long 型 id 序列化为字符串，防止前端精度丢失。
 * </p>
 *
 * @author bory
 * @date 2026-11-29
 */
public class PurchaseOrderOptionVO
{
    /** 采购订单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购订单号 */
    private String poNo;

    /** 供应商ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** 供应商名称 */
    private String supplierName;

    /** 下单日期 */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate orderDate;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPoNo() { return poNo; }
    public void setPoNo(String poNo) { this.poNo = poNo; }

    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }

    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }

    public LocalDate getOrderDate() { return orderDate; }
    public void setOrderDate(LocalDate orderDate) { this.orderDate = orderDate; }

    @Override
    public String toString()
    {
        return new ToStringBuilder(this, ToStringStyle.MULTI_LINE_STYLE)
                .append("id", getId())
                .append("poNo", getPoNo())
                .append("supplierId", getSupplierId())
                .append("supplierName", getSupplierName())
                .append("orderDate", getOrderDate())
                .toString();
    }
}
