package com.bory.crm.invoice.domain;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * CRM-06 销售开票申请明细，字段严格对应 crm_invoice_application_item（不含 version）。
 */
@TableName("crm_invoice_application_item")
public class CrmInvoiceApplicationItem extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("application_id")
    private Long applicationId;

    @TableField("line_no")
    private Integer lineNo;

    @TableField(value = "product_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long productId;

    @TableField(value = "product_code", updateStrategy = FieldStrategy.ALWAYS)
    private String productCode;

    @TableField("product_name")
    private String productName;

    @TableField(value = "specification", updateStrategy = FieldStrategy.ALWAYS)
    private String specification;

    @TableField(value = "unit_code", updateStrategy = FieldStrategy.ALWAYS)
    private String unitCode;

    @TableField(value = "quantity", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal quantity;

    @TableField(value = "unit_price", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal unitPrice;

    @TableField("untaxed_amount")
    private BigDecimal untaxedAmount;

    @TableField("tax_rate")
    private BigDecimal taxRate;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @TableField(value = "invoice_item_category", updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceItemCategory;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getSpecification() { return specification; }
    public void setSpecification(String specification) { this.specification = specification; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getInvoiceItemCategory() { return invoiceItemCategory; }
    public void setInvoiceItemCategory(String invoiceItemCategory) { this.invoiceItemCategory = invoiceItemCategory; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
