package com.bory.fms.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

/** 应收核销明细：反核销置 REVERSED 保留审计痕迹，不物理删除 */
@TableName("fm_ar_writeoff")
public class FmArWriteoff extends FmsBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("receipt_id")
    private Long receiptId;

    @TableField("invoice_id")
    private Long invoiceId;

    /** 客户端请求号：非空时作为核销幂等键 */
    @TableField("request_id")
    private String requestId;

    @TableField("write_off_amount")
    private BigDecimal writeOffAmount;

    @TableField("write_off_date")
    private LocalDate writeOffDate;

    @TableField("status")
    private String status;

    @TableField("reversed_at")
    private LocalDateTime reversedAt;

    @TableField("reversed_by")
    private String reversedBy;

    @TableField("reversed_reason")
    private String reversedReason;

    @TableField(exist = false)
    private String invoiceNo;

    @TableField(exist = false)
    private LocalDate invoiceDate;

    @TableField(exist = false)
    private String receiptNo;

    @TableField(exist = false)
    private LocalDate receiptDate;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getReceiptId()
    {
        return receiptId;
    }

    public void setReceiptId(Long receiptId)
    {
        this.receiptId = receiptId;
    }

    public Long getInvoiceId()
    {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId)
    {
        this.invoiceId = invoiceId;
    }

    public String getRequestId()
    {
        return requestId;
    }

    public void setRequestId(String requestId)
    {
        this.requestId = requestId;
    }

    public BigDecimal getWriteOffAmount()
    {
        return writeOffAmount;
    }

    public void setWriteOffAmount(BigDecimal writeOffAmount)
    {
        this.writeOffAmount = writeOffAmount;
    }

    public LocalDate getWriteOffDate()
    {
        return writeOffDate;
    }

    public void setWriteOffDate(LocalDate writeOffDate)
    {
        this.writeOffDate = writeOffDate;
    }

    public String getStatus()
    {
        return status;
    }

    public void setStatus(String status)
    {
        this.status = status;
    }

    public LocalDateTime getReversedAt()
    {
        return reversedAt;
    }

    public void setReversedAt(LocalDateTime reversedAt)
    {
        this.reversedAt = reversedAt;
    }

    public String getReversedBy()
    {
        return reversedBy;
    }

    public void setReversedBy(String reversedBy)
    {
        this.reversedBy = reversedBy;
    }

    public String getReversedReason()
    {
        return reversedReason;
    }

    public void setReversedReason(String reversedReason)
    {
        this.reversedReason = reversedReason;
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

    public String getReceiptNo()
    {
        return receiptNo;
    }

    public void setReceiptNo(String receiptNo)
    {
        this.receiptNo = receiptNo;
    }

    public LocalDate getReceiptDate()
    {
        return receiptDate;
    }

    public void setReceiptDate(LocalDate receiptDate)
    {
        this.receiptDate = receiptDate;
    }
}
