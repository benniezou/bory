package com.bory.fms.ap.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.NotNull;

/** 付款核销请求：0 < 核销金额 ≤ min(发票未付, 付款未核销) */
public class ApWriteoffRequest
{
    @NotNull(message = "发票不能为空")
    private Long invoiceId;

    @NotNull(message = "付款单不能为空")
    private Long paymentId;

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

    public Long getPaymentId()
    {
        return paymentId;
    }

    public void setPaymentId(Long paymentId)
    {
        this.paymentId = paymentId;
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
