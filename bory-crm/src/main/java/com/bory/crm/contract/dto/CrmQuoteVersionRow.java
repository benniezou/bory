package com.bory.crm.contract.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM-04 读取 crm_quote_version（连同 crm_quote 的客户/联系人/负责人/编号）的只读投影，
 * 避免合同模块直接依赖 quote 模块的 Java 类。
 */
public class CrmQuoteVersionRow
{
    private Long id;
    private Long companyId;
    private Long quoteId;
    private Integer versionNo;
    private String versionCode;
    private String currencyCode;
    private BigDecimal exchangeRate;
    private Integer taxIncluded;
    private BigDecimal subtotalAmount;
    private BigDecimal discountAmount;
    private BigDecimal untaxedAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private LocalDate validFrom;
    private LocalDate validUntil;
    private String customerNameSnapshot;
    private String contactNameSnapshot;
    private String contactPhoneSnapshot;
    private String contactEmailSnapshot;
    private String shippingAddressSnapshot;
    private String paymentTerms;
    private String deliveryTerms;
    private LocalDate deliveryDate;
    private String warrantyTerms;
    private String otherTerms;
    private Long quoteFileId;
    private String customerFeedback;
    private String approvalStatus;
    private String versionStatus;
    private LocalDateTime confirmedAt;
    private Long quoteCustomerId;
    private Long quoteContactId;
    private Long quoteOwnerEmployeeId;
    private Long quoteDeptId;
    private String quoteNo;
    private String quoteStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getCompanyId() { return companyId; }
    public void setCompanyId(Long companyId) { this.companyId = companyId; }
    public Long getQuoteId() { return quoteId; }
    public void setQuoteId(Long quoteId) { this.quoteId = quoteId; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getVersionCode() { return versionCode; }
    public void setVersionCode(String versionCode) { this.versionCode = versionCode; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public Integer getTaxIncluded() { return taxIncluded; }
    public void setTaxIncluded(Integer taxIncluded) { this.taxIncluded = taxIncluded; }
    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public void setSubtotalAmount(BigDecimal subtotalAmount) { this.subtotalAmount = subtotalAmount; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public BigDecimal getUntaxedAmount() { return untaxedAmount; }
    public void setUntaxedAmount(BigDecimal untaxedAmount) { this.untaxedAmount = untaxedAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public void setTaxAmount(BigDecimal taxAmount) { this.taxAmount = taxAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public LocalDate getValidFrom() { return validFrom; }
    public void setValidFrom(LocalDate validFrom) { this.validFrom = validFrom; }
    public LocalDate getValidUntil() { return validUntil; }
    public void setValidUntil(LocalDate validUntil) { this.validUntil = validUntil; }
    public String getCustomerNameSnapshot() { return customerNameSnapshot; }
    public void setCustomerNameSnapshot(String customerNameSnapshot) { this.customerNameSnapshot = customerNameSnapshot; }
    public String getContactNameSnapshot() { return contactNameSnapshot; }
    public void setContactNameSnapshot(String contactNameSnapshot) { this.contactNameSnapshot = contactNameSnapshot; }
    public String getContactPhoneSnapshot() { return contactPhoneSnapshot; }
    public void setContactPhoneSnapshot(String contactPhoneSnapshot) { this.contactPhoneSnapshot = contactPhoneSnapshot; }
    public String getContactEmailSnapshot() { return contactEmailSnapshot; }
    public void setContactEmailSnapshot(String contactEmailSnapshot) { this.contactEmailSnapshot = contactEmailSnapshot; }
    public String getShippingAddressSnapshot() { return shippingAddressSnapshot; }
    public void setShippingAddressSnapshot(String shippingAddressSnapshot) { this.shippingAddressSnapshot = shippingAddressSnapshot; }
    public String getPaymentTerms() { return paymentTerms; }
    public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
    public String getDeliveryTerms() { return deliveryTerms; }
    public void setDeliveryTerms(String deliveryTerms) { this.deliveryTerms = deliveryTerms; }
    public LocalDate getDeliveryDate() { return deliveryDate; }
    public void setDeliveryDate(LocalDate deliveryDate) { this.deliveryDate = deliveryDate; }
    public String getWarrantyTerms() { return warrantyTerms; }
    public void setWarrantyTerms(String warrantyTerms) { this.warrantyTerms = warrantyTerms; }
    public String getOtherTerms() { return otherTerms; }
    public void setOtherTerms(String otherTerms) { this.otherTerms = otherTerms; }
    public Long getQuoteFileId() { return quoteFileId; }
    public void setQuoteFileId(Long quoteFileId) { this.quoteFileId = quoteFileId; }
    public String getCustomerFeedback() { return customerFeedback; }
    public void setCustomerFeedback(String customerFeedback) { this.customerFeedback = customerFeedback; }
    public String getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(String approvalStatus) { this.approvalStatus = approvalStatus; }
    public String getVersionStatus() { return versionStatus; }
    public void setVersionStatus(String versionStatus) { this.versionStatus = versionStatus; }
    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
    public Long getQuoteCustomerId() { return quoteCustomerId; }
    public void setQuoteCustomerId(Long quoteCustomerId) { this.quoteCustomerId = quoteCustomerId; }
    public Long getQuoteContactId() { return quoteContactId; }
    public void setQuoteContactId(Long quoteContactId) { this.quoteContactId = quoteContactId; }
    public Long getQuoteOwnerEmployeeId() { return quoteOwnerEmployeeId; }
    public void setQuoteOwnerEmployeeId(Long quoteOwnerEmployeeId) { this.quoteOwnerEmployeeId = quoteOwnerEmployeeId; }
    public Long getQuoteDeptId() { return quoteDeptId; }
    public void setQuoteDeptId(Long quoteDeptId) { this.quoteDeptId = quoteDeptId; }
    public String getQuoteNo() { return quoteNo; }
    public void setQuoteNo(String quoteNo) { this.quoteNo = quoteNo; }
    public String getQuoteStatus() { return quoteStatus; }
    public void setQuoteStatus(String quoteStatus) { this.quoteStatus = quoteStatus; }
}
