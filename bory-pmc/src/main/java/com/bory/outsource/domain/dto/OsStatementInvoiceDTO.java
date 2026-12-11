package com.bory.outsource.domain.dto;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

/**
 * 委外对账单开票登记入参。
 *
 * @author bory
 * @date 2026-12-02
 */
public class OsStatementInvoiceDTO
{
    /** 发票号 */
    @NotBlank(message = "发票号不能为空")
    private String invoiceNo;

    /** 开票日期，空默认今天 */
    private LocalDate invoiceDate;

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
}
