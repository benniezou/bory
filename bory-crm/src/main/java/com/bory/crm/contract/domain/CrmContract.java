package com.bory.crm.contract.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * CRM-04 销售合同主档（crm_contract）。
 */
@TableName("crm_contract")
public class CrmContract extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("contract_no")
    private String contractNo;

    @TableField(value = "contract_name", updateStrategy = FieldStrategy.ALWAYS)
    private String contractName;

    @TableField(value = "contract_type", updateStrategy = FieldStrategy.ALWAYS)
    private String contractType;

    @TableField(value = "dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(value = "owner_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerEmployeeId;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "contact_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contactId;

    @TableField("source_quote_id")
    private Long sourceQuoteId;

    @TableField("source_quote_version_id")
    private Long sourceQuoteVersionId;

    @TableField(value = "seller_name_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String sellerNameSnapshot;

    @TableField("customer_name_snapshot")
    private String customerNameSnapshot;

    @TableField(value = "customer_contact_name_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String customerContactNameSnapshot;

    @TableField(value = "customer_taxpayer_no_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String customerTaxpayerNoSnapshot;

    @TableField(value = "currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String currencyCode;

    @TableField(value = "exchange_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal exchangeRate;

    @TableField(value = "tax_included", updateStrategy = FieldStrategy.ALWAYS)
    private Integer taxIncluded;

    @TableField(value = "original_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal originalAmount;

    @TableField(value = "current_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal currentAmount;

    @TableField(value = "contract_version", updateStrategy = FieldStrategy.ALWAYS)
    private Integer contractVersion;

    @TableField(value = "signed_contract_file_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long signedContractFileId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "signed_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate signedDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "effective_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate effectiveDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "expiry_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate expiryDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "delivery_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate deliveryDate;

    @TableField(value = "payment_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentTerms;

    @TableField(value = "delivery_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryTerms;

    @TableField(value = "warranty_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String warrantyTerms;

    @TableField(value = "other_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String otherTerms;

    @TableField(value = "contract_status", updateStrategy = FieldStrategy.ALWAYS)
    private String contractStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "signed_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime signedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "completed_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime completedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "terminated_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime terminatedAt;

    @TableField(value = "termination_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String terminationReason;

    @TableField(value = "last_change_no", updateStrategy = FieldStrategy.ALWAYS)
    private Integer lastChangeNo;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }
    public String getContractName() { return contractName; }
    public void setContractName(String contractName) { this.contractName = contractName; }
    public String getContractType() { return contractType; }
    public void setContractType(String contractType) { this.contractType = contractType; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContactId() { return contactId; }
    public void setContactId(Long contactId) { this.contactId = contactId; }
    public Long getSourceQuoteId() { return sourceQuoteId; }
    public void setSourceQuoteId(Long sourceQuoteId) { this.sourceQuoteId = sourceQuoteId; }
    public Long getSourceQuoteVersionId() { return sourceQuoteVersionId; }
    public void setSourceQuoteVersionId(Long sourceQuoteVersionId) { this.sourceQuoteVersionId = sourceQuoteVersionId; }
    public String getSellerNameSnapshot() { return sellerNameSnapshot; }
    public void setSellerNameSnapshot(String sellerNameSnapshot) { this.sellerNameSnapshot = sellerNameSnapshot; }
    public String getCustomerNameSnapshot() { return customerNameSnapshot; }
    public void setCustomerNameSnapshot(String customerNameSnapshot) { this.customerNameSnapshot = customerNameSnapshot; }
    public String getCustomerContactNameSnapshot() { return customerContactNameSnapshot; }
    public void setCustomerContactNameSnapshot(String customerContactNameSnapshot) { this.customerContactNameSnapshot = customerContactNameSnapshot; }
    public String getCustomerTaxpayerNoSnapshot() { return customerTaxpayerNoSnapshot; }
    public void setCustomerTaxpayerNoSnapshot(String customerTaxpayerNoSnapshot) { this.customerTaxpayerNoSnapshot = customerTaxpayerNoSnapshot; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public Integer getTaxIncluded() { return taxIncluded; }
    public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }
    public BigDecimal getOriginalAmount() { return originalAmount; }
    public void setOriginalAmount(BigDecimal originalAmount) { this.originalAmount = originalAmount; }
    public BigDecimal getCurrentAmount() { return currentAmount; }
    public void setCurrentAmount(BigDecimal currentAmount) { this.currentAmount = currentAmount; }
    public Integer getContractVersion() { return contractVersion; }
    public void setContractVersion(Integer contractVersion) { this.contractVersion = contractVersion; }
    public Long getSignedContractFileId() { return signedContractFileId; }
    public void setSignedContractFileId(Long signedContractFileId) { this.signedContractFileId = signedContractFileId; }
    public LocalDate getSignedDate() { return signedDate; }
    public void setSignedDate(LocalDate signedDate) { this.signedDate = signedDate; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
    public String getDeliveryTerms() { return deliveryTerms; }
    public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
    public String getWarrantyTerms() { return warrantyTerms; }
    public void setWarrantyTerms(String warrantyTerms) { this.warrantyTerms = warrantyTerms; }
    public String getOtherTerms() { return otherTerms; }
    public void setOtherTerms(String otherTerms) { this.otherTerms = otherTerms; }
    public String getContractStatus() { return contractStatus; }
    public void setContractStatus(String contractStatus) { this.contractStatus = contractStatus; }
    public LocalDateTime getSignedAt() { return signedAt; }
    public void setSignedAt(LocalDateTime signedAt) { this.signedAt = signedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public LocalDateTime getTerminatedAt() { return terminatedAt; }
    public void setTerminatedAt(LocalDateTime terminatedAt) { this.terminatedAt = terminatedAt; }
    public String getTerminationReason() { return terminationReason; }
    public void setTerminationReason(String terminationReason) { this.terminationReason = terminationReason; }
    public Integer getLastChangeNo() { return lastChangeNo; }
    public void setLastChangeNo(Integer lastChangeNo) { this.lastChangeNo = lastChangeNo; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
