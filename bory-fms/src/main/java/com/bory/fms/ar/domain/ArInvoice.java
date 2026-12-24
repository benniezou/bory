package com.bory.fms.ar.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
/** 应收发票主表：金额全部由行汇总派生，received/outstanding 由核销明细维护 */
@TableName("fm_ar_invoice")
public class ArInvoice extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("invoice_no")
    private String invoiceNo;

    @TableField("invoice_date")
    private LocalDate invoiceDate;

    @TableField("due_date")
    private LocalDate dueDate;

    @TableField("customer_id")
    private Long customerId;

    @TableField("customer_code")
    private String customerCode;

    @TableField("customer_name")
    private String customerName;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("exchange_rate")
    private BigDecimal exchangeRate;

    @TableField("amount_excl_tax")
    private BigDecimal amountExclTax;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("amount_incl_tax")
    private BigDecimal amountInclTax;

    @TableField("received_amount")
    private BigDecimal receivedAmount;

    @TableField("outstanding_amount")
    private BigDecimal outstandingAmount;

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

    @TableField("source_system")
    private String sourceSystem;

    @TableField("source_type")
    private String sourceType;

    @TableField("source_id")
    private Long sourceId;

    @TableField("source_no")
    private String sourceNo;

    @TableField("source_key")
    private String sourceKey;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getInvoiceNo()
    {
        return invoiceNo;
    }

    public void setInvoiceNo(String invoiceNo)
    {
        this.invoiceNo = invoiceNo;
    }

    public LocalDate getInvoiceDate()
    {
        return invoiceDate;
    }

    public void setInvoiceDate(LocalDate invoiceDate)
    {
        this.invoiceDate = invoiceDate;
    }

    public LocalDate getDueDate()
    {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate)
    {
        this.dueDate = dueDate;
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

    public BigDecimal getAmountExclTax()
    {
        return amountExclTax;
    }

    public void setAmountExclTax(BigDecimal amountExclTax)
    {
        this.amountExclTax = amountExclTax;
    }

    public BigDecimal getTaxAmount()
    {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount)
    {
        this.taxAmount = taxAmount;
    }

    public BigDecimal getAmountInclTax()
    {
        return amountInclTax;
    }

    public void setAmountInclTax(BigDecimal amountInclTax)
    {
        this.amountInclTax = amountInclTax;
    }

    public BigDecimal getReceivedAmount()
    {
        return receivedAmount;
    }

    public void setReceivedAmount(BigDecimal receivedAmount)
    {
        this.receivedAmount = receivedAmount;
    }

    public BigDecimal getOutstandingAmount()
    {
        return outstandingAmount;
    }

    public void setOutstandingAmount(BigDecimal outstandingAmount)
    {
        this.outstandingAmount = outstandingAmount;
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

    public String getSourceSystem()
    {
        return sourceSystem;
    }

    public void setSourceSystem(String sourceSystem)
    {
        this.sourceSystem = sourceSystem;
    }

    public String getSourceType()
    {
        return sourceType;
    }

    public void setSourceType(String sourceType)
    {
        this.sourceType = sourceType;
    }

    public Long getSourceId()
    {
        return sourceId;
    }

    public void setSourceId(Long sourceId)
    {
        this.sourceId = sourceId;
    }

    public String getSourceNo()
    {
        return sourceNo;
    }

    public void setSourceNo(String sourceNo)
    {
        this.sourceNo = sourceNo;
    }

    public String getSourceKey()
    {
        return sourceKey;
    }

    public void setSourceKey(String sourceKey)
    {
        this.sourceKey = sourceKey;
    }
}
