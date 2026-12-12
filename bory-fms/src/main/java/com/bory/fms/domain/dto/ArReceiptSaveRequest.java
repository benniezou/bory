package com.bory.fms.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 应收收款单保存请求：第一期仅 CNY、金额必须大于 0 */
public class ArReceiptSaveRequest
{
    private Long id;

    private Integer version;

    /** 客户端请求号：新增时非空则作为创建幂等键 */
    @Size(max = 64, message = "请求号不能超过 64 字")
    private String requestId;

    @NotNull(message = "收款日期不能为空")
    private LocalDate receiptDate;

    private Long customerId;

    @Size(max = 50, message = "客户编码不能超过 50 字")
    private String customerCode;

    @NotBlank(message = "客户名称不能为空")
    @Size(max = 200, message = "客户名称不能超过 200 字")
    private String customerName;

    @Size(max = 30, message = "收款方式不能超过 30 字")
    private String receiptMethod;

    /** 第一期仅支持 CNY；留空按 CNY */
    private String currencyCode;

    @NotNull(message = "收款金额不能为空")
    private BigDecimal amount;

    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Integer getVersion()
    {
        return version;
    }

    public void setVersion(Integer version)
    {
        this.version = version;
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

    public BigDecimal getAmount()
    {
        return amount;
    }

    public void setAmount(BigDecimal amount)
    {
        this.amount = amount;
    }

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }
}
