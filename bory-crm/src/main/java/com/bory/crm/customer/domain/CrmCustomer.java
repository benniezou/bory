package com.bory.crm.customer.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.common.domain.CrmMainEntity;

@TableName("crm_customer")
public class CrmCustomer extends CrmMainEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("customer_code")
    private String customerCode;

    @TableField(value = "customer_name", updateStrategy = FieldStrategy.ALWAYS)
    private String customerName;

    @TableField(value = "customer_short_name", updateStrategy = FieldStrategy.ALWAYS)
    private String customerShortName;

    @TableField(value = "customer_type", updateStrategy = FieldStrategy.ALWAYS)
    private String customerType;

    @TableField(value = "customer_source", updateStrategy = FieldStrategy.ALWAYS)
    private String customerSource;

    @TableField(value = "customer_category", updateStrategy = FieldStrategy.ALWAYS)
    private String customerCategory;

    @TableField(value = "customer_level", updateStrategy = FieldStrategy.ALWAYS)
    private String customerLevel;

    @TableField(value = "industry_code", updateStrategy = FieldStrategy.ALWAYS)
    private String industryCode;

    @TableField(value = "parent_customer_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long parentCustomerId;

    @TableField(value = "country_code", updateStrategy = FieldStrategy.ALWAYS)
    private String countryCode;

    @TableField(value = "website", updateStrategy = FieldStrategy.ALWAYS)
    private String website;

    @TableField(value = "main_phone", updateStrategy = FieldStrategy.ALWAYS)
    private String mainPhone;

    @TableField(value = "main_email", updateStrategy = FieldStrategy.ALWAYS)
    private String mainEmail;

    @TableField(value = "taxpayer_no", updateStrategy = FieldStrategy.ALWAYS)
    private String taxpayerNo;

    @TableField(value = "registration_no", updateStrategy = FieldStrategy.ALWAYS)
    private String registrationNo;

    @TableField(value = "legal_representative", updateStrategy = FieldStrategy.ALWAYS)
    private String legalRepresentative;

    @TableField(value = "dept_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(value = "owner_employee_id", updateStrategy = FieldStrategy.ALWAYS)
    private Long ownerEmployeeId;

    @TableField(value = "credit_limit", updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal creditLimit;

    @TableField(value = "credit_currency_code", updateStrategy = FieldStrategy.ALWAYS)
    private String creditCurrencyCode;

    @TableField(value = "payment_term_code", updateStrategy = FieldStrategy.ALWAYS)
    private String paymentTermCode;

    @TableField(value = "customer_status", updateStrategy = FieldStrategy.ALWAYS)
    private String customerStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "status_changed_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime statusChangedAt;

    @TableField(value = "status_reason", updateStrategy = FieldStrategy.ALWAYS)
    private String statusReason;

    @TableField(value = "is_key_customer", updateStrategy = FieldStrategy.ALWAYS)
    private Integer isKeyCustomer;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @TableField(value = "first_business_date", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate firstBusinessDate;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(value = "last_activity_at", updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime lastActivityAt;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public String getCustomerCode() { return customerCode; }
    public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public String getCustomerShortName() { return customerShortName; }
    public void setCustomerShortName(String customerShortName) { this.customerShortName = customerShortName; }
    public String getCustomerType() { return customerType; }
    public void setCustomerType(String customerType) { this.customerType = customerType; }
    public String getCustomerSource() { return customerSource; }
    public void setCustomerSource(String customerSource) { this.customerSource = customerSource; }
    public String getCustomerCategory() { return customerCategory; }
    public void setCustomerCategory(String customerCategory) { this.customerCategory = customerCategory; }
    public String getCustomerLevel() { return customerLevel; }
    public void setCustomerLevel(String customerLevel) { this.customerLevel = customerLevel; }
    public String getIndustryCode() { return industryCode; }
    public void setIndustryCode(String industryCode) { this.industryCode = industryCode; }
    public Long getParentCustomerId() { return parentCustomerId; }
    public void setParentCustomerId(Long parentCustomerId) { this.parentCustomerId = parentCustomerId; }
    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }
    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
    public String getMainPhone() { return mainPhone; }
    public void setMainPhone(String mainPhone) { this.mainPhone = mainPhone; }
    public String getMainEmail() { return mainEmail; }
    public void setMainEmail(String mainEmail) { this.mainEmail = mainEmail; }
    public String getTaxpayerNo() { return taxpayerNo; }
    public void setTaxpayerNo(String taxpayerNo) { this.taxpayerNo = taxpayerNo; }
    public String getRegistrationNo() { return registrationNo; }
    public void setRegistrationNo(String registrationNo) { this.registrationNo = registrationNo; }
    public String getLegalRepresentative() { return legalRepresentative; }
    public void setLegalRepresentative(String legalRepresentative) { this.legalRepresentative = legalRepresentative; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getOwnerEmployeeId() { return ownerEmployeeId; }
    public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }
    public String getCreditCurrencyCode() { return creditCurrencyCode; }
    public void setCreditCurrencyCode(String creditCurrencyCode) { this.creditCurrencyCode = creditCurrencyCode; }
    public String getPaymentTermCode() { return paymentTermCode; }
    public void setPaymentTermCode(String paymentTermCode) { this.paymentTermCode = paymentTermCode; }
    public String getCustomerStatus() { return customerStatus; }
    public void setCustomerStatus(String customerStatus) { this.customerStatus = customerStatus; }
    public LocalDateTime getStatusChangedAt() { return statusChangedAt; }
    public void setStatusChangedAt(LocalDateTime statusChangedAt) { this.statusChangedAt = statusChangedAt; }
    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }
    public Integer getIsKeyCustomer() { return isKeyCustomer; }
    public void setIsKeyCustomer(Integer isKeyCustomer) { this.isKeyCustomer = isKeyCustomer; }
    public LocalDate getFirstBusinessDate() { return firstBusinessDate; }
    public void setFirstBusinessDate(LocalDate firstBusinessDate) { this.firstBusinessDate = firstBusinessDate; }
    public LocalDateTime getLastActivityAt() { return lastActivityAt; }
    public void setLastActivityAt(LocalDateTime lastActivityAt) { this.lastActivityAt = lastActivityAt; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
