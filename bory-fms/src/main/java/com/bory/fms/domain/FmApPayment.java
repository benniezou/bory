package com.bory.fms.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 应付付款单：applied/unapplied 由核销明细维护，unapplied = amount − applied */
@TableName("fm_ap_payment")
public class FmApPayment extends FmsBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("payment_no")
    private String paymentNo;

    /** 客户端请求号：非空时作为创建幂等键 */
    @TableField("request_id")
    private String requestId;

    @TableField("payment_date")
    private LocalDate paymentDate;

    @TableField("supplier_id")
    private Long supplierId;

    @TableField("supplier_code")
    private String supplierCode;

    @TableField("supplier_name")
    private String supplierName;

    @TableField("payment_method")
    private String paymentMethod;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("exchange_rate")
    private BigDecimal exchangeRate;

    @TableField("amount")
    private BigDecimal amount;

    @TableField("applied_amount")
    private BigDecimal appliedAmount;

    @TableField("unapplied_amount")
    private BigDecimal unappliedAmount;

    @TableField("status")
    private String status;

    @TableField("voucher_id")
    private Long voucherId;

    @TableField("reversal_voucher_id")
    private Long reversalVoucherId;

    @TableField("posted_at")
    private LocalDateTime postedAt;

    @TableField("reversed_at")
    private LocalDateTime reversedAt;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getPaymentNo()
    {
        return paymentNo;
    }

    public void setPaymentNo(String paymentNo)
    {
        this.paymentNo = paymentNo;
    }

    public String getRequestId()
    {
        return requestId;
    }

    public void setRequestId(String requestId)
    {
        this.requestId = requestId;
    }

    public LocalDate getPaymentDate()
    {
        return paymentDate;
    }

    public void setPaymentDate(LocalDate paymentDate)
    {
        this.paymentDate = paymentDate;
    }

    public Long getSupplierId()
    {
        return supplierId;
    }

    public void setSupplierId(Long supplierId)
    {
        this.supplierId = supplierId;
    }

    public String getSupplierCode()
    {
        return supplierCode;
    }

    public void setSupplierCode(String supplierCode)
    {
        this.supplierCode = supplierCode;
    }

    public String getSupplierName()
    {
        return supplierName;
    }

    public void setSupplierName(String supplierName)
    {
        this.supplierName = supplierName;
    }

    public String getPaymentMethod()
    {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod)
    {
        this.paymentMethod = paymentMethod;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public BigDecimal getExchangeRate()
    {
        return exchangeRate;
    }

    public void setExchangeRate(BigDecimal exchangeRate)
    {
        this.exchangeRate = exchangeRate;
    }

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }

    public BigDecimal getAppliedAmount()
    {
        return appliedAmount;
    }

    public void setAppliedAmount(BigDecimal appliedAmount)
    {
        this.appliedAmount = appliedAmount;
    }

    public BigDecimal getUnappliedAmount()
    {
        return unappliedAmount;
    }

    public void setUnappliedAmount(BigDecimal unappliedAmount)
    {
        this.unappliedAmount = unappliedAmount;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public Long getVoucherId()
    {
        return voucherId;
    }

    public void setVoucherId(Long voucherId)
    {
        this.voucherId = voucherId;
    }

    public Long getReversalVoucherId()
    {
        return reversalVoucherId;
    }

    public void setReversalVoucherId(Long reversalVoucherId)
    {
        this.reversalVoucherId = reversalVoucherId;
    }

    public LocalDateTime getPostedAt()
    {
        return postedAt;
    }

    public void setPostedAt(LocalDateTime postedAt)
    {
        this.postedAt = postedAt;
    }

    public LocalDateTime getReversedAt()
    {
        return reversedAt;
    }

    public void setReversedAt(LocalDateTime reversedAt)
    {
        this.reversedAt = reversedAt;
    }
}
