package com.bory.crm.invoice.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * CRM-06 销售开票申请主表，字段严格对应 crm_invoice_application（含 version）。
 */
@TableName("crm_invoice_application")
public class CrmInvoiceApplication extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("application_no")
    private String applicationNo;

    @TableField("customer_id")
    private Long customerId;

    @TableField("contract_id")
    private Long contractId;

    @TableField("application_type")
    private String applicationType;

    @TableField(value = "original_invoice_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long originalInvoiceId;

    @TableField("customer_name_snapshot")
    private String customerNameSnapshot;

    @TableField(value = "taxpayer_no_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String taxpayerNoSnapshot;

    @TableField(value = "invoice_address_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceAddressSnapshot;

    @TableField(value = "invoice_phone_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String invoicePhoneSnapshot;

    @TableField(value = "bank_name_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String bankNameSnapshot;

    @TableField(value = "bank_account_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String bankAccountSnapshot;

    @TableField("invoice_type")
    private String invoiceType;

    @TableField(value = "invoice_title_type", updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceTitleType;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("tax_included")
    private Integer taxIncluded;

    @TableField("untaxed_amount")
    private BigDecimal untaxedAmount;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @TableField(value = "application_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String applicationReason;

    @TableField("application_status")
    private String applicationStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "submitted_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "erp_submitted_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime erpSubmittedAt;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getApplicationNo() { return applicationNo; }
    public void setApplicationNo(String applicationNo) { this.applicationNo = applicationNo; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public String getApplicationType() { return applicationType; }
    public void setApplicationType(String applicationType) { this.applicationType = applicationType; }
    public Long getOriginalInvoiceId() { return originalInvoiceId; }
    public void setOriginalInvoiceId(Long originalInvoiceId) { this.originalInvoiceId = originalInvoiceId; }
    public String getCustomerNameSnapshot() { return customerNameSnapshot; }
    public void setCustomerNameSnapshot(String customerNameSnapshot) { this.customerNameSnapshot = customerNameSnapshot; }
    public String getTaxpayerNoSnapshot() { return taxpayerNoSnapshot; }
    public void setTaxpayerNoSnapshot(String taxpayerNoSnapshot) { this.taxpayerNoSnapshot = taxpayerNoSnapshot; }
    public String getInvoiceAddressSnapshot() { return invoiceAddressSnapshot; }
    public void setInvoiceAddressSnapshot(String invoiceAddressSnapshot) { this.invoiceAddressSnapshot = invoiceAddressSnapshot; }
    public String getInvoicePhoneSnapshot() { return invoicePhoneSnapshot; }
    public void setInvoicePhoneSnapshot(String invoicePhoneSnapshot) { this.invoicePhoneSnapshot = invoicePhoneSnapshot; }
    public String getBankNameSnapshot() { return bankNameSnapshot; }
    public void setBankNameSnapshot(String bankNameSnapshot) { this.bankNameSnapshot = bankNameSnapshot; }
    public String getBankAccountSnapshot() { return bankAccountSnapshot; }
    public void setBankAccountSnapshot(String bankAccountSnapshot) { this.bankAccountSnapshot = bankAccountSnapshot; }
    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
    public String getInvoiceTitleType() { return invoiceTitleType; }
    public void setInvoiceTitleType(String invoiceTitleType) { this.invoiceTitleType = invoiceTitleType; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public Integer getTaxIncluded() { return taxIncluded; }
    public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }
    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getApplicationReason() { return applicationReason; }
    public void setApplicationReason(String applicationReason) { this.applicationReason = applicationReason; }
    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public LocalDateTime getErpSubmittedAt() { return erpSubmittedAt; }
    public void setErpSubmittedAt(LocalDateTime erpSubmittedAt) { this.erpSubmittedAt = erpSubmittedAt; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
