package com.bory.sales.crm.dto;

import java.math.BigDecimal;

public class SalesCrmCustomer
{
    private Long id;
    private String customerCode;
    private String customerName;
    private String status;
    private String currency;
    private BigDecimal taxRate;
    private String paymentTerm;
    private BigDecimal creditLimit;
    private Long defaultWarehouseSiteId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public String getPaymentTerm() { return paymentTerm; }
    public void setPaymentTerm(String paymentTerm) { this.paymentTerm = paymentTerm; }

    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    public Long getDefaultWarehouseSiteId() { return defaultWarehouseSiteId; }
    public void setDefaultWarehouseSiteId(Long defaultWarehouseSiteId) { this.defaultWarehouseSiteId = defaultWarehouseSiteId; }
}
