package com.bory.fms.ar.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 应收发票保存请求：抬头金额不接受入参，全部由行汇总派生（服务端计算）。
 * 行税额可留空（按税率自动算），也可手填用于尾差调整。
 */
public class ArInvoiceSaveRequest
{
    private Long id;

    private Integer version;

    @NotNull(message = "开票日期不能为空")
    private LocalDate invoiceDate;

    private LocalDate dueDate;

    private Long customerId;

    @Size(max = 50, message = "客户编码不能超过 50 字")
    private String customerCode;

    @NotBlank(message = "客户名称不能为空")
    @Size(max = 200, message = "客户名称不能超过 200 字")
    private String customerName;

    /** 第一期仅支持 CNY；留空按 CNY */
    private String currencyCode;

    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;

    @NotNull(message = "发票至少需要一行明细")
    @Valid
    private List<Line> lines;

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

    public String getRemark()
    {
        return remark;
    }

    public void setRemark(String remark)
    {
        this.remark = remark;
    }

    public List<Line> getLines()
    {
        return lines;
    }

    public void setLines(List<Line> lines)
    {
        this.lines = lines;
    }

    public static class Line
    {
        @Size(max = 50, message = "物料编码不能超过 50 字")
        private String itemCode;

        @NotBlank(message = "品名不能为空")
        @Size(max = 200, message = "品名不能超过 200 字")
        private String itemName;

        @NotNull(message = "数量不能为空")
        private BigDecimal qty;

        @NotNull(message = "不含税单价不能为空")
        private BigDecimal priceExclTax;

        /** 税率 0.13 = 13%；留空按 0 */
        private BigDecimal taxRate;

        /** 留空按税率自动计算；手填用于尾差调整 */
        private BigDecimal taxAmount;

        public String getItemCode()
        {
            return itemCode;
        }

        public void setItemCode(String itemCode)
        {
            this.itemCode = itemCode;
        }

        public String getItemName()
        {
            return itemName;
        }

        public void setItemName(String itemName)
        {
            this.itemName = itemName;
        }

        public BigDecimal getQty()
        {
            return qty;
        }

        public void setQty(BigDecimal qty)
        {
            this.qty = qty;
        }

        public BigDecimal getPriceExclTax()
        {
            return priceExclTax;
        }

        public void setPriceExclTax(BigDecimal priceExclTax)
        {
            this.priceExclTax = priceExclTax;
        }

        public BigDecimal getTaxRate()
        {
            return taxRate;
        }

        public void setTaxRate(BigDecimal taxRate)
        {
            this.taxRate = taxRate;
        }

        public BigDecimal getTaxAmount()
        {
            return taxAmount;
        }

        public void setTaxAmount(BigDecimal taxAmount)
        {
            this.taxAmount = taxAmount;
        }
    }
}
