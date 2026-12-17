package com.bory.gad.expense.bill.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 行政费用单新增/修改请求（expense_no 由服务端发号，不接受手工编号）。 */
public class ExpenseBillUpsertRequest {

    private Long companyId;
    private Long siteId;
    private String expenseNo;
    private String expenseTitle;
    private String expenseType;
    private String sourceDomain;
    private String sourceBusinessType;
    private Long sourceBusinessId;
    private String sourceBusinessNo;
    private Long sourceLineId;
    private String sourceEventId;
    private Long expenseCategoryId;
    private LocalDate expenseDate;
    private LocalDate accountingDate;
    private Long departmentId;
    private String departmentName;
    private Long responsibleEmployeeId;
    private String responsibleName;
    private Long supplierId;
    private String supplierName;
    private String invoiceNo;
    private LocalDate invoiceDate;
    private String invoiceType;
    private String currencyCode;
    private BigDecimal exchangeRate;
    private BigDecimal netAmount;
    private BigDecimal taxAmount;
    private BigDecimal grossAmount;
    private String baseCurrencyCode;
    private BigDecimal baseNetAmount;
    private BigDecimal baseTaxAmount;
    private BigDecimal baseGrossAmount;
    private String expenseDescription;
    private String reason;

    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getSiteId() { return siteId; }
    public void setSiteId(Long siteId) { this.siteId = siteId; }
    public String getExpenseNo() { return expenseNo; }
    public void setExpenseNo(String expenseNo) { this.expenseNo = expenseNo; }
    public String getExpenseTitle() { return expenseTitle; }
    public void setExpenseTitle(String expenseTitle) { this.expenseTitle = expenseTitle; }
    public String getExpenseType() { return expenseType; }
    public void setExpenseType(String expenseType) { this.expenseType = expenseType; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getSourceBusinessType() { return sourceBusinessType; }
    public void setSourceBusinessType(String sourceBusinessType) { this.sourceBusinessType = sourceBusinessType; }
    public Long getSourceBusinessId() { return sourceBusinessId; }
    public void setSourceBusinessId(Long sourceBusinessId) { this.sourceBusinessId = sourceBusinessId; }
    public String getSourceBusinessNo() { return sourceBusinessNo; }
    public void setSourceBusinessNo(String sourceBusinessNo) { this.sourceBusinessNo = sourceBusinessNo; }
    public Long getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(Long sourceLineId) { this.sourceLineId = sourceLineId; }
    public String getSourceEventId() { return sourceEventId; }
    public void setSourceEventId(String sourceEventId) { this.sourceEventId = sourceEventId; }
    public Long getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(Long expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }
    public LocalDate getAccountingDate() { return accountingDate; }
    public void setAccountingDate(LocalDate accountingDate) { this.accountingDate = accountingDate; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public Long getResponsibleEmployeeId() { return responsibleEmployeeId; }
    public void setResponsibleEmployeeId(Long responsibleEmployeeId) { this.responsibleEmployeeId = responsibleEmployeeId; }
    public String getResponsibleName() { return responsibleName; }
    public void setResponsibleName(String responsibleName) { this.responsibleName = responsibleName; }
    public Long getSupplierId() { return supplierId; }
    public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public String getInvoiceNo() { return invoiceNo; }
    public void setInvoiceNo(String invoiceNo) { this.invoiceNo = invoiceNo; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public BigDecimal getNetAmount() { return netAmount; }
    public void setNetAmount(BigDecimal netAmount) { this.netAmount = netAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getGrossAmount() { return grossAmount; }
    public void setGrossAmount(BigDecimal grossAmount) { this.grossAmount = grossAmount; }
    public String getBaseCurrencyCode() { return baseCurrencyCode; }
    public void setBaseCurrencyCode(String baseCurrencyCode) { this.baseCurrencyCode = baseCurrencyCode; }
    public BigDecimal getBaseNetAmount() { return baseNetAmount; }
    public void setBaseNetAmount(BigDecimal baseNetAmount) { this.baseNetAmount = baseNetAmount; }
    public BigDecimal getBaseTaxAmount() { return baseTaxAmount; }
    public void setBaseTaxAmount(BigDecimal baseTaxAmount) { this.baseTaxAmount = baseTaxAmount; }
    public BigDecimal getBaseGrossAmount() { return baseGrossAmount; }
    public void setBaseGrossAmount(BigDecimal baseGrossAmount) { this.baseGrossAmount = baseGrossAmount; }
    public String getExpenseDescription() { return expenseDescription; }
    public void setExpenseDescription(String expenseDescription) { this.expenseDescription = expenseDescription; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
