package com.bory.crm.customer.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.bory.crm.common.domain.CrmAuditEntity;

@TableName("crm_customer_address")
public class CrmCustomerAddress extends CrmAuditEntity
{
    private static final long serialVersionUID = 1L;

    @TableField("customer_id")
    private Long customerId;

    @TableField(value = "address_name", updateStrategy = FieldStrategy.ALWAYS)
    private String addressName;

    @TableField(value = "address_type", updateStrategy = FieldStrategy.ALWAYS)
    private String addressType;

    @TableField(value = "country_code", updateStrategy = FieldStrategy.ALWAYS)
    private String countryCode;

    @TableField(value = "province", updateStrategy = FieldStrategy.ALWAYS)
    private String province;

    @TableField(value = "city", updateStrategy = FieldStrategy.ALWAYS)
    private String city;

    @TableField(value = "district", updateStrategy = FieldStrategy.ALWAYS)
    private String district;

    @TableField(value = "postal_code", updateStrategy = FieldStrategy.ALWAYS)
    private String postalCode;

    @TableField(value = "address_line", updateStrategy = FieldStrategy.ALWAYS)
    private String addressLine;

    @TableField(value = "contact_name", updateStrategy = FieldStrategy.ALWAYS)
    private String contactName;

    @TableField(value = "contact_phone", updateStrategy = FieldStrategy.ALWAYS)
    private String contactPhone;

    @TableField(value = "is_default", updateStrategy = FieldStrategy.ALWAYS)
    private Integer isDefault;

    @TableField(value = "address_status", updateStrategy = FieldStrategy.ALWAYS)
    private String addressStatus;

    @TableField(value = "remarks", updateStrategy = FieldStrategy.ALWAYS)
    private String remarks;

    public Long getCustomerId() { return customerId; }
    public void setCustomerId(Long customerId) { this.customerId = customerId; }
    public String getAddressName() { return addressName; }
    public void setAddressName(String addressName) { this.addressName = addressName; }
    public String getAddressType() { return addressType; }
    public void setAddressType(String addressType) { this.addressType = addressType; }
    public String getCountryCode() { return countryCode; }
    public void setCountryCode(String countryCode) { this.countryCode = countryCode; }
    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getPostalCode() { return postalCode; }
    public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
    public String getAddressLine() { return addressLine; }
    public void setAddressLine(String addressLine) { this.addressLine = addressLine; }
    public String getContactName() { return contactName; }
    public void setContactName(String contactName) { this.contactName = contactName; }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
    public Integer getIsDefault() { return isDefault; }
    public void setIsDefault(Integer isDefault) { this.isDefault = isDefault; }
    public String getAddressStatus() { return addressStatus; }
    public void setAddressStatus(String addressStatus) { this.addressStatus = addressStatus; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
}
