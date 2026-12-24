package com.bory.crm.customer.vo;

import java.math.BigDecimal;

/**
 * 客户下拉选项（销售下单兼容旧 ERP Customer 字段）。
 */
public class CrmCustomerOptionVO
{
    private Long id;
    private String customerCode;
    private String customerName;
    private String shortName;
    private String customerType;
    private String customerLevel;
    private String industry;
    private String creditCode;
    private String invoiceTitle;
    private BigDecimal taxRate;
    private BigDecimal creditLimit;
    private String paymentTerm;
    private String currency;
    private Long defaultWarehouseSiteId;
    private String isAlsoSupplier;
    private Long linkedSupplierId;
    private String status;
    private String customerStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getShortName() { return shortName; }
    public void setShortName(String shortName) { this.shortName = shortName; }

    public String getCustomerType() { return customerType; }
    public void setCustomerType(String customerType) { this.customerType = customerType; }

    public String getCustomerLevel() { return customerLevel; }
    public void setCustomerLevel(String customerLevel) { this.customerLevel = customerLevel; }

    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }

    public String getCreditCode() { return creditCode; }
    public void setCreditCode(String creditCode) { this.creditCode = creditCode; }

    public String getInvoiceTitle() { return invoiceTitle; }
    public void setInvoiceTitle(String invoiceTitle) { this.invoiceTitle = invoiceTitle; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Long getDefaultWarehouseSiteId() { return defaultWarehouseSiteId; }
    public void setDefaultWarehouseSiteId(Long defaultWarehouseSiteId) { this.defaultWarehouseSiteId = defaultWarehouseSiteId; }

    public String getIsAlsoSupplier() { return isAlsoSupplier; }
    public void setIsAlsoSupplier(String isAlsoSupplier) { this.isAlsoSupplier = isAlsoSupplier; }

    public Long getLinkedSupplierId() { return linkedSupplierId; }
    public void setLinkedSupplierId(Long linkedSupplierId) { this.linkedSupplierId = linkedSupplierId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCustomerStatus() { return customerStatus; }
    public void setCustomerStatus(String customerStatus) { this.customerStatus = customerStatus; }
}
