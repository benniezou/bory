package com.bory.fms.ap.domain;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import com.bory.fms.base.domain.FinanceBaseEntity;
/** 应付发票行：expense_subject_id 为行级借方科目，装配凭证时按科目分组；含税 = 不含税 + 税额 */
@TableName("fm_ap_invoice_line")
public class ApInvoiceLine extends FinanceBaseEntity
{
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @TableField("invoice_id")
    private Long invoiceId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField("expense_subject_id")
    private Long expenseSubjectId;

    @TableField("item_code")
    private String itemCode;

    @TableField("item_name")
    private String itemName;

    @TableField("qty")
    private BigDecimal qty;

    @TableField("price_excl_tax")
    private BigDecimal priceExclTax;

    @TableField("tax_rate")
    private BigDecimal taxRate;

    @TableField("amount_excl_tax")
    private BigDecimal amountExclTax;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("amount_incl_tax")
    private BigDecimal amountInclTax;

    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public Long getInvoiceId()
    {
        return invoiceId;
    }

    public void setInvoiceId(Long invoiceId)
    {
        this.invoiceId = invoiceId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Long getExpenseSubjectId()
    {
        return expenseSubjectId;
    }

    public void setExpenseSubjectId(Long expenseSubjectId)
    {
        this.expenseSubjectId = expenseSubjectId;
    }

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
}
