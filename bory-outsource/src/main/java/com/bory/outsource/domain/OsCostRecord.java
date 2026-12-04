package com.bory.outsource.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.common.core.domain.BaseEntity;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

/**
 * 委外费用/对账明细表，对应数据库表 os_cost_record。
 * <p>
 * 费用记录：(receipt_detail_id, fee_type) 唯一；ADJUSTMENT 可无收货行，其余费用类型必须绑定收货明细。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
@TableName("os_cost_record")
public class OsCostRecord extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键ID，雪花算法生成 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String costNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long receiptDetailId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long supplierId;

    /** PROCESSING_FEE/MATERIAL_DEDUCT/ADJUSTMENT */
    private String feeType;

    private BigDecimal qty;

    private BigDecimal unitPrice;

    private BigDecimal amount;

    private BigDecimal untaxedAmount;

    private String dutyParty;

    private LocalDate bizDate;

    private String reconcileStatus;

    private String reconcileNo;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getCostNo()
    {
        return costNo;
    }

    public void setCostNo(String costNo)
    {
        this.costNo = costNo;
    }

    public Long getOrderId()
    {
        return orderId;
    }

    public void setOrderId(Long orderId)
    {
        this.orderId = orderId;
    }

    public Long getOrderDetailId()
    {
        return orderDetailId;
    }

    public void setOrderDetailId(Long orderDetailId)
    {
        this.orderDetailId = orderDetailId;
    }

    public Long getReceiptDetailId()
    {
        return receiptDetailId;
    }

    public void setReceiptDetailId(Long receiptDetailId)
    {
        this.receiptDetailId = receiptDetailId;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getFeeType()
    {
        return feeType;
    }

    public void setFeeType(String feeType)
    {
        this.feeType = feeType;
    }

    public BigDecimal getQty()
    {
        return qty;
    }

    public void setQty(BigDecimal qty)
    {
        this.qty = qty;
    }

    public BigDecimal getUnitPrice()
    {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice)
    {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }

    public BigDecimal getUntaxedAmount()
    {
        return untaxedAmount;
    }

    public void setUntaxedAmount(BigDecimal untaxedAmount)
    {
        this.untaxedAmount = untaxedAmount;
    }

    public String getDutyParty()
    {
        return dutyParty;
    }

    public void setDutyParty(String dutyParty)
    {
        this.dutyParty = dutyParty;
    }

    public LocalDate getBizDate()
    {
        return bizDate;
    }

    public void setBizDate(LocalDate bizDate)
    {
        this.bizDate = bizDate;
    }

    public String getReconcileStatus()
    {
        return reconcileStatus;
    }

    public void setReconcileStatus(String reconcileStatus)
    {
        this.reconcileStatus = reconcileStatus;
    }

    public String getReconcileNo()
    {
        return reconcileNo;
    }

    public void setReconcileNo(String reconcileNo)
    {
        this.reconcileNo = reconcileNo;
    }
}
