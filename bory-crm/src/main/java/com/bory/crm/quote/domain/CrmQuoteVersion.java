package com.bory.crm.quote.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

/**
 * 销售报价版本表 crm_quote_version
 */
@TableName("crm_quote_version")
public class CrmQuoteVersion extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("quote_id")
    private Long quoteId;

    @TableField("version_no")
    private Integer versionNo;

    @TableField("version_code")
    private String versionCode;

    @TableField(value = "currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String currencyCode;

    @TableField(value = "exchange_rate", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal exchangeRate;

    @TableField(value = "tax_included", updateStrategy = FieldStrategy.ALWAYS)
    private Integer taxIncluded;

    @TableField(value = "subtotal_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal subtotalAmount;

    @TableField(value = "discount_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal discountAmount;

    @TableField(value = "untaxed_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal untaxedAmount;

    @TableField(value = "tax_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal taxAmount;

    @TableField(value = "total_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal totalAmount;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "valid_from", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate validFrom;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "valid_until", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate validUntil;

    @TableField(value = "customer_name_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String customerNameSnapshot;

    @TableField(value = "contact_name_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String contactNameSnapshot;

    @TableField(value = "contact_phone_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String contactPhoneSnapshot;

    @TableField(value = "contact_email_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String contactEmailSnapshot;

    @TableField(value = "shipping_address_snapshot", updateStrategy = FieldStrategy.ALWAYS)
    private String shippingAddressSnapshot;

    @TableField(value = "payment_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentTerms;

    @TableField(value = "delivery_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryTerms;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "delivery_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate deliveryDate;

    @TableField(value = "warranty_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String warrantyTerms;

    @TableField(value = "other_terms", updateStrategy = FieldStrategy.ALWAYS)
    private String otherTerms;

    @TableField(value = "quote_file_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long quoteFileId;

    @TableField(value = "send_method", updateStrategy = FieldStrategy.ALWAYS)
    private String sendMethod;

    @TableField(value = "send_remark", updateStrategy = FieldStrategy.ALWAYS)
    private String sendRemark;

    @TableField(value = "customer_feedback", updateStrategy = FieldStrategy.ALWAYS)
    private String customerFeedback;

    @TableField(value = "approval_status", updateStrategy = FieldStrategy.ALWAYS)
    private String approvalStatus;

    @TableField(value = "version_status", updateStrategy = FieldStrategy.ALWAYS)
    private String versionStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "submitted_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "approved_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime approvedAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "sent_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime sentAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "confirmed_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime confirmedAt;

    @TableField(value = "revision_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String revisionReason;

    @TableField(value = "customer_feedback_remark", updateStrategy = FieldStrategy.ALWAYS)
    private String customerFeedbackRemark;

    public Long getQuoteId()
    {
        return quoteId;
    }

    public void setQuoteId(Long quoteId)
    {
        this.quoteId = quoteId;
    }

    public Integer getVersionNo()
    {
        return versionNo;
    }

    public void setVersionNo(Integer versionNo)
    {
        this.versionNo = versionNo;
    }

    public String getVersionCode()
    {
        return versionCode;
    }

    public void setVersionCode(String versionCode)
    {
        this.versionCode = versionCode;
    }

    public String getCurrencyCode()
    {
        return currencyCode;
    }

    public void setCurrencyCode(String currencyCode)
    {
        this.currencyCode = currencyCode;
    }

    public BigDecimal getExchangeRate()
    {
        return exchangeRate;
    }

    public void setExchangeRate(BigDecimal exchangeRate)
    {
        this.exchangeRate = exchangeRate;
    }

    public Integer getTaxIncluded()
    {
        return taxIncluded;
    }

    public void setTaxIncluded(Integer taxIncluded)
    {
        this.taxIncluded = taxIncluded;
    }

    public BigDecimal getSubtotalAmount()
    {
        return subtotalAmount;
    }

    public void setSubtotalAmount(BigDecimal subtotalAmount)
    {
        this.subtotalAmount = subtotalAmount;
    }

    public BigDecimal getDiscountAmount()
    {
        return discountAmount;
    }

    public void setDiscountAmount(BigDecimal discountAmount)
    {
        this.discountAmount = discountAmount;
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

    public LocalDate getValidFrom()
    {
        return validFrom;
    }

    public void setValidFrom(LocalDate validFrom)
    {
        this.validFrom = validFrom;
    }

    public LocalDate getValidUntil()
    {
        return validUntil;
    }

    public void setValidUntil(LocalDate validUntil)
    {
        this.validUntil = validUntil;
    }

    public String getCustomerNameSnapshot()
    {
        return customerNameSnapshot;
    }

    public void setCustomerNameSnapshot(String customerNameSnapshot)
    {
        this.customerNameSnapshot = customerNameSnapshot;
    }

    public String getContactNameSnapshot()
    {
        return contactNameSnapshot;
    }

    public void setContactNameSnapshot(String contactNameSnapshot)
    {
        this.contactNameSnapshot = contactNameSnapshot;
    }

    public String getContactPhoneSnapshot()
    {
        return contactPhoneSnapshot;
    }

    public void setContactPhoneSnapshot(String contactPhoneSnapshot)
    {
        this.contactPhoneSnapshot = contactPhoneSnapshot;
    }

    public String getContactEmailSnapshot()
    {
        return contactEmailSnapshot;
    }

    public void setContactEmailSnapshot(String contactEmailSnapshot)
    {
        this.contactEmailSnapshot = contactEmailSnapshot;
    }

    public String getShippingAddressSnapshot()
    {
        return shippingAddressSnapshot;
    }

    public void setShippingAddressSnapshot(String shippingAddressSnapshot)
    {
        this.shippingAddressSnapshot = shippingAddressSnapshot;
    }

    public String getPaymentTerms()
    {
        return paymentTerms;
    }

    public void setPaymentTerms(String paymentTerms)
    {
        this.paymentTerms = paymentTerms;
    }

    public String getDeliveryTerms()
    {
        return deliveryTerms;
    }

    public void setDeliveryTerms(String deliveryTerms)
    {
        this.deliveryTerms = deliveryTerms;
    }

    public LocalDate getDeliveryDate()
    {
        return deliveryDate;
    }

    public void setDeliveryDate(LocalDate deliveryDate)
    {
        this.deliveryDate = deliveryDate;
    }

    public String getWarrantyTerms()
    {
        return warrantyTerms;
    }

    public void setWarrantyTerms(String warrantyTerms)
    {
        this.warrantyTerms = warrantyTerms;
    }

    public String getOtherTerms()
    {
        return otherTerms;
    }

    public void setOtherTerms(String otherTerms)
    {
        this.otherTerms = otherTerms;
    }

    public Long getQuoteFileId()
    {
        return quoteFileId;
    }

    public void setQuoteFileId(Long quoteFileId)
    {
        this.quoteFileId = quoteFileId;
    }

    public String getSendMethod()
    {
        return sendMethod;
    }

    public void setSendMethod(String sendMethod)
    {
        this.sendMethod = sendMethod;
    }

    public String getSendRemark()
    {
        return sendRemark;
    }

    public void setSendRemark(String sendRemark)
    {
        this.sendRemark = sendRemark;
    }

    public String getCustomerFeedback()
    {
        return customerFeedback;
    }

    public void setCustomerFeedback(String customerFeedback)
    {
        this.customerFeedback = customerFeedback;
    }

    public String getApprovalStatus()
    {
        return approvalStatus;
    }

    public void setApprovalStatus(String approvalStatus)
    {
        this.approvalStatus = approvalStatus;
    }

    public String getVersionStatus()
    {
        return versionStatus;
    }

    public void setVersionStatus(String versionStatus)
    {
        this.versionStatus = versionStatus;
    }

    public LocalDateTime getSubmittedAt()
    {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt)
    {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getApprovedAt()
    {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt)
    {
        this.approvedAt = approvedAt;
    }

    public LocalDateTime getSentAt()
    {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt)
    {
        this.sentAt = sentAt;
    }

    public LocalDateTime getConfirmedAt()
    {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt)
    {
        this.confirmedAt = confirmedAt;
    }

    public String getRevisionReason()
    {
        return revisionReason;
    }

    public void setRevisionReason(String revisionReason)
    {
        this.revisionReason = revisionReason;
    }

    public String getCustomerFeedbackRemark()
    {
        return customerFeedbackRemark;
    }

    public void setCustomerFeedbackRemark(String customerFeedbackRemark)
    {
        this.customerFeedbackRemark = customerFeedbackRemark;
    }
}
