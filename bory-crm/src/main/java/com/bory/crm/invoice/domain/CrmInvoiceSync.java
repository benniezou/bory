package com.bory.crm.invoice.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * CRM-06 ERP 发票同步记录，字段严格对应 crm_invoice_sync（含 version）。
 */
@TableName("crm_invoice_sync")
public class CrmInvoiceSync extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("source_system")
    private String sourceSystem;

    @TableField("source_company_id")
    private Long sourceCompanyId;

    @TableField("erp_document_id")
    private String erpDocumentId;

    @TableField("erp_document_code")
    private String erpDocumentCode;

    @TableField(value = "invoice_number", updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceNumber;

    @TableField(value = "invoice_code", updateStrategy = FieldStrategy.ALWAYS)
    private String invoiceCode;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "application_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long applicationId;

    @TableField(value = "original_erp_invoice_id", updateStrategy = FieldStrategy.ALWAYS)
    private String originalErpInvoiceId;

    @TableField(value = "red_erp_invoice_id", updateStrategy = FieldStrategy.ALWAYS)
    private String redErpInvoiceId;

    @TableField("invoice_type")
    private String invoiceType;

    @TableField("invoice_direction")
    private String invoiceDirection;

    @TableField("customer_name_snapshot")
    private String customerNameSnapshot;

    @TableField(value = "taxpayer_no_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String taxpayerNoSnapshot;

    @TableField("currency_code")
    private String currencyCode;

    @TableField("untaxed_amount")
    private BigDecimal untaxedAmount;

    @TableField("tax_amount")
    private BigDecimal taxAmount;

    @TableField("total_amount")
    private BigDecimal totalAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "invoice_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate invoiceDate;

    @TableField("invoice_status")
    private String invoiceStatus;

    @TableField(value = "red_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String redReason;

    @TableField(value = "erp_status", updateStrategy = FieldStrategy.ALWAYS)
    private String erpStatus;

    @TableField("sync_status")
    private String syncStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "last_sync_time", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lastSyncTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "source_updated_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime sourceUpdatedAt;

    public String getSourceSystem() { return sourceSystem; }
    public void setSourceSystem(String sourceSystem) { this.sourceSystem = sourceSystem; }
    public Long getSourceCompanyId() { return sourceCompanyId; }
    public void setSourceCompanyId(Long sourceCompanyId) { this.sourceCompanyId = sourceCompanyId; }
    public String getErpDocumentId() { return erpDocumentId; }
    public void setErpDocumentId(String erpDocumentId) { this.erpDocumentId = erpDocumentId; }
    public String getErpDocumentCode() { return erpDocumentCode; }
    public void setErpDocumentCode(String erpDocumentCode) { this.erpDocumentCode = erpDocumentCode; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
    public String getInvoiceCode() { return invoiceCode; }
    public void setInvoiceCode(String invoiceCode) { this.invoiceCode = invoiceCode; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getApplicationId() { return applicationId; }
    public void setApplicationId(Long applicationId) { this.applicationId = applicationId; }
    public String getOriginalErpInvoiceId() { return originalErpInvoiceId; }
    public void setOriginalErpInvoiceId(String originalErpInvoiceId) { this.originalErpInvoiceId = originalErpInvoiceId; }
    public String getRedErpInvoiceId() { return redErpInvoiceId; }
    public void setRedErpInvoiceId(String redErpInvoiceId) { this.redErpInvoiceId = redErpInvoiceId; }
    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }
    public String getInvoiceDirection() { return invoiceDirection; }
    public void setInvoiceDirection(String invoiceDirection) { this.invoiceDirection = invoiceDirection; }
    public String getCustomerNameSnapshot() { return customerNameSnapshot; }
    public void setCustomerNameSnapshot(String customerNameSnapshot) { this.customerNameSnapshot = customerNameSnapshot; }
    public String getTaxpayerNoSnapshot() { return taxpayerNoSnapshot; }
    public void setTaxpayerNoSnapshot(String taxpayerNoSnapshot) { this.taxpayerNoSnapshot = taxpayerNoSnapshot; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public void setInvoiceDate(LocalDate invoiceDate) { this.invoiceDate = invoiceDate; }
    public String getInvoiceStatus() { return invoiceStatus; }
    public void setInvoiceStatus(String invoiceStatus) { this.invoiceStatus = invoiceStatus; }
    public String getRedReason() { return redReason; }
    public void setRedReason(String redReason) { this.redReason = redReason; }
    public String getErpStatus() { return erpStatus; }
    public void setErpStatus(String erpStatus) { this.erpStatus = erpStatus; }
    public String getSyncStatus() { return syncStatus; }
    public void setSyncStatus(String syncStatus) { this.syncStatus = syncStatus; }
    public LocalDateTime getLastSyncTime() { return lastSyncTime; }
    public void setLastSyncTime(LocalDateTime lastSyncTime) { this.lastSyncTime = lastSyncTime; }
    public LocalDateTime getSourceUpdatedAt() { return sourceUpdatedAt; }
    public void setSourceUpdatedAt(LocalDateTime sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
}
