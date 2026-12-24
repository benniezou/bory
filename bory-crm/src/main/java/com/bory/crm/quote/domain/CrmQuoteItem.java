package com.bory.crm.quote.domain;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * 销售报价明细表 crm_quote_item
 */
@TableName("crm_quote_item")
public class CrmQuoteItem extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("quote_id")
    private Long quoteId;

    @TableField("quote_version_id")
    private Long quoteVersionId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField(value = "sort_order", updateStrategy = FieldStrategy.ALWAYS)
    private Integer sortOrder;

    @TableField(value = "product_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long productId;

    @TableField(value = "product_code", updateStrategy = FieldStrategy.ALWAYS)
    private String productCode;

    @TableField(value = "product_name", updateStrategy = FieldStrategy.ALWAYS)
    private String productName;

    @TableField(value = "specification", updateStrategy = FieldStrategy.ALWAYS)
    private String specification;

    @TableField(value = "unit_code", updateStrategy = FieldStrategy.ALWAYS)
    private String unitCode;

    @TableField(value = "quantity", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;

    @TableField(value = "unit_price", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal unitPrice;

    @TableField(value = "discount_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal discountRate;

    @TableField(value = "discount_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal discountAmount;

    @TableField(value = "tax_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal taxRate;

    @TableField(value = "untaxed_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal untaxedAmount;

    @TableField(value = "tax_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal taxAmount;

    @TableField(value = "total_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal totalAmount;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public Long getQuoteId()
    {
        return quoteId;
    }

    public void setQuoteId(Long quoteId)
    {
        this.quoteId = quoteId;
    }

    public Long getQuoteVersionId()
    {
        return quoteVersionId;
    }

    public void setQuoteVersionId(Long quoteVersionId)
    {
        this.quoteVersionId = quoteVersionId;
    }

    public Integer getLineNo()
    {
        return lineNo;
    }

    public void setLineNo(Integer lineNo)
    {
        this.lineNo = lineNo;
    }

    public Integer getSortOrder()
    {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder)
    {
        this.sortOrder = sortOrder;
    }

    public Long getProductId()
    {
        return productId;
    }

    public void setProductId(Long productId)
    {
        this.productId = productId;
    }

    public String getProductCode()
    {
        return productCode;
    }

    public void setProductCode(String productCode)
    {
        this.productCode = productCode;
    }

    public String getProductName()
    {
        return productName;
    }

    public void setProductName(String productName)
    {
        this.productName = productName;
    }

    public String getSpecification()
    {
        return specification;
    }

    public void setSpecification(String specification)
    {
        this.specification = specification;
    }

    public String getUnitCode()
    {
        return unitCode;
    }

    public void setUnitCode(String unitCode)
    {
        this.unitCode = unitCode;
    }

    public BigDecimal getQuantity()
    {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity)
    {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice()
    {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice)
    {
        this.unitPrice = unitPrice;
    }

    public BigDecimal getDiscountRate()
    {
        return discountRate;
    }

    public void setDiscountRate(BigDecimal discountRate)
    {
        this.discountRate = discountRate;
    }

    public BigDecimal getDiscountAmount()
    {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount)
    {
        this.discountAmount = discountAmount;
    }

    public BigDecimal getTaxRate()
    {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate)
    {
        this.taxRate = taxRate;
    }

    public BigDecimal getUntaxedAmount()
    {
        return untaxedAmount;
    }

    public void setUntaxedAmount(BigDecimal untaxedAmount)
    {
        this.untaxedAmount = untaxedAmount;
    }

    public BigDecimal getTaxAmount()
    {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount)
    {
        this.taxAmount = taxAmount;
    }

    public BigDecimal getTotalAmount()
    {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount)
    {
        this.totalAmount = totalAmount;
    }

    public String getRemarks()
    {
        return remarks;
    }

    public void setRemarks(String remarks)
    {
        this.remarks = remarks;
    }
}
