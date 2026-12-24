package com.bory.crm.receivable.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_payment_record")
public class CrmPaymentRecord extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("payment_no")
    private String paymentNo;

    @TableField(value = "customer_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long customerId;

    @TableField(value = "contract_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long contractId;

    @TableField(value = "receivable_plan_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long receivablePlanId;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "payment_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate paymentDate;

    @TableField(value = "payment_amount", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal paymentAmount;

    @TableField(value = "currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String currencyCode;

    @TableField(value = "payer_name", updateStrategy = FieldStrategy.ALWAYS)
    private String payerName;

    @TableField(value = "payment_reference", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentReference;

    @TableField(value = "payment_method", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentMethod;

    @TableField(value = "payment_status", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentStatus;

    @TableField(value = "erp_receipt_id", updateStrategy = FieldStrategy.ALWAYS)
    private String erpReceiptId;

    @TableField(value = "verification_remark", updateStrategy = FieldStrategy.ALWAYS)
    private String verificationRemark;

    @TableField(value = "submitted_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long submittedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "submitted_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime submittedAt;

    @TableField(value = "verified_by", updateStrategy = FieldStrategy.ALWAYS)
    private Long verifiedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "verified_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime verifiedAt;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getPaymentNo() { return paymentNo; }
    public void setPaymentNo(String paymentNo) { this.paymentNo = paymentNo; }
    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public Long getContractId() { return contractId; }
    public void setContractId(Long contractId) { this.contractId = contractId; }
    public Long getReceivablePlanId() { return receivablePlanId; }
    public void setReceivablePlanId(Long receivablePlanId) { this.receivablePlanId = receivablePlanId; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public String getCurrencyCode() { return currencyCode; }
    public void setCurrencyCode(String currencyCode) { this.currencyCode = currencyCode; }
    public String getPayerName() { return payerName; }
    public void setPayerName(String payerName) { this.payerName = payerName; }
    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }
    public String getErpReceiptId() { return erpReceiptId; }
    public void setErpReceiptId(String erpReceiptId) { this.erpReceiptId = erpReceiptId; }
    public String getVerificationRemark() { return verificationRemark; }
    public void setVerificationRemark(String verificationRemark) { this.verificationRemark = verificationRemark; }
    public Long getSubmittedBy() { return submittedBy; }
    public void setSubmittedBy(Long submittedBy) { this.submittedBy = submittedBy; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
    public Long getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
