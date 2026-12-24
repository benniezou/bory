package com.bory.fms.ar.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;

/** 收款核销请求：0 < 核销金额 ≤ min(发票未收, 收款未核销) */
public class ArWriteoffRequest
{
    @NotNull(message = "发票不能为空")
    private Long invoiceId;

    @NotNull(message = "收款单不能为空")
    private Long receiptId;

    @NotNull(message = "核销金额不能为空")
    private BigDecimal amount;

    @NotNull(message = "核销日期不能为空")
    private LocalDate writeOffDate;

    public Long getInvoiceId()
    {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId)
    {
        this.invoiceId = invoiceId;
    }

    public Long getReceiptId()
    {
        return receiptId;
    }

    public void setReceiptId(Long receiptId)
    {
        this.receiptId = receiptId;
    }

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }

    public LocalDate getWriteOffDate()
    {
        return writeOffDate;
    }

    public void setWriteOffDate(LocalDate writeOffDate)
    {
        this.writeOffDate = writeOffDate;
    }
}
