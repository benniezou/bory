package com.bory.crm.contract.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmAuditEntity;

/**
 * CRM-04 合同明细（crm_contract_item）。
 */
@TableName("crm_contract_item")
public class CrmContractItem extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("contract_id")
    private Long contractId;

    @TableField(value = "line_no", updateStrategy = FieldStrategy.ALWAYS)
    private Integer lineNo;

    @TableField(value = "source_quote_item_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long sourceQuoteItemId;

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

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "delivery_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate deliveryDate;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Integer getLineNo() { return lineNo; }
    public void setLineNo(Integer lineNo) { this.lineNo = lineNo; }
    public Long getSourceQuoteItemId() { return sourceQuoteItemId; }
    public void setSourceQuoteItemId(Long sourceQuoteItemId) { this.sourceQuoteItemId = sourceQuoteItemId; }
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
    public BigDecimal getDiscountRate() { return discountRate; }
    public void setDiscountRate(BigDecimal discountRate) { this.discountRate = discountRate; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }
    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
