package com.bory.fms.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 应收收款单：applied/unapplied 由核销明细维护，unapplied = amount − applied */
@TableName("fm_ar_receipt")
public class FmArReceipt extends FmsBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("receipt_no")
    private String receiptNo;

    /** 客户端请求号：非空时作为创建幂等键 */
    @TableField("request_id")
    private String requestId;

    @TableField("receipt_date")
    private LocalDate receiptDate;

    @TableField("customer_id")
    private Long customerId;

    @TableField("customer_code")
    private String customerCode;

    @TableField("customer_name")
    private String customerName;

    @TableField("receipt_method")
    private String receiptMethod;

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

    public String getReceiptNo()
    {
        return receiptNo;
    }

    public void setReceiptNo(String receiptNo)
    {
        this.receiptNo = receiptNo;
    }

    public String getRequestId()
    {
        return requestId;
    }

    public void setRequestId(String requestId)
    {
        this.requestId = requestId;
    }

    public LocalDate getReceiptDate()
    {
        return receiptDate;
    }

    public void setReceiptDate(LocalDate receiptDate)
    {
        this.receiptDate = receiptDate;
    }

    public Long getCustomerId()
    {
        return customerId;
    }

    public void setCustomerId(Long customerId)
    {
        this.customerId = customerId;
    }

    public String getCustomerCode()
    {
        return customerCode;
    }

    public void setCustomerCode(String customerCode)
    {
        this.customerCode = customerCode;
    }

    public String getCustomerName()
    {
        return customerName;
    }

    public void setCustomerName(String customerName)
    {
        this.customerName = customerName;
    }

    public String getReceiptMethod()
    {
        return receiptMethod;
    }

    public void setReceiptMethod(String receiptMethod)
    {
        this.receiptMethod = receiptMethod;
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
