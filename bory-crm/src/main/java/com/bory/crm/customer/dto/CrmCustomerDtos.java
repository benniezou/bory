package com.bory.crm.customer.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.bory.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * CRM-01 客户管理请求与查询对象。
 */
public final class CrmCustomerDtos
{
    private CrmCustomerDtos()
    {
    }

    public static class Query extends BaseEntity
    {
        private static final long serialVersionUID = 1L;

        private String keyword;
        private String customerName;
        private String customerCode;
        private String customerType;
        private String customerSource;
        private String customerCategory;
        private String customerLevel;
        private String customerStatus;
        private Long ownerEmployeeId;
        private Integer isKeyCustomer;

        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
        public String getCustomerName() { return customerName; }
        public void setCustomerName(String customerName) { this.customerName = customerName; }
        public String getCustomerCode() { return customerCode; }
        public void setCustomerCode(String customerCode) { this.customerCode = customerCode; }
        public String getCustomerType() { return customerType; }
        public void setCustomerType(String customerType) { this.customerType = customerType; }
        public String getCustomerSource() { return customerSource; }
        public void setCustomerSource(String customerSource) { this.customerSource = customerSource; }
        public String getCustomerCategory() { return customerCategory; }
        public void setCustomerCategory(String customerCategory) { this.customerCategory = customerCategory; }
        public String getCustomerLevel() { return customerLevel; }
        public void setCustomerLevel(String customerLevel) { this.customerLevel = customerLevel; }
        public String getCustomerStatus() { return customerStatus; }
        public void setCustomerStatus(String customerStatus) { this.customerStatus = customerStatus; }
        public Long getOwnerEmployeeId() { return ownerEmployeeId; }
        public void setOwnerEmployeeId(Long ownerEmployeeId) { this.ownerEmployeeId = ownerEmployeeId; }
        public Integer getIsKeyCustomer() { return isKeyCustomer; }
        public void setIsKeyCustomer(Integer isKeyCustomer) { this.isKeyCustomer = isKeyCustomer; }
    }

    public record SaveRequest(
            @NotBlank(message = "客户名称不能为空") @Size(max = 200, message = "客户名称不能超过200个字符") String customerName,
            @Size(max = 100, message = "客户简称不能超过100个字符") String customerShortName,
            @Size(max = 32, message = "客户类型不能超过32个字符") String customerType,
            @Size(max = 32, message = "客户来源不能超过32个字符") String customerSource,
            @Size(max = 32, message = "客户分类不能超过32个字符") String customerCategory,
            @Size(max = 32, message = "客户等级不能超过32个字符") String customerLevel,
            @Size(max = 32, message = "行业分类不能超过32个字符") String industryCode,
            Long parentCustomerId,
            @Size(max = 8, message = "国家或地区代码不能超过8个字符") String countryCode,
            @Size(max = 255, message = "官网不能超过255个字符") String website,
            @Size(max = 40, message = "联系电话不能超过40个字符") String mainPhone,
            @Size(max = 160, message = "邮箱不能超过160个字符") String mainEmail,
            @Size(max = 64, message = "税务识别号不能超过64个字符") String taxpayerNo,
            @Size(max = 64, message = "工商注册号不能超过64个字符") String registrationNo,
            @Size(max = 100, message = "法定代表人不能超过100个字符") String legalRepresentative,
            Long deptId,
            Long ownerEmployeeId,
            @DecimalMin(value = "0", message = "信用额度不能为负数") BigDecimal creditLimit,
            @Size(max = 12, message = "币种不能超过12个字符") String creditCurrencyCode,
            @Size(max = 32, message = "付款条件不能超过32个字符") String paymentTermCode,
            Integer isKeyCustomer,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate firstBusinessDate,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks,
            Integer version)
    {
    }

    public record StatusRequest(
            @NotBlank(message = "客户状态不能为空") String customerStatus,
            @NotBlank(message = "状态变更原因不能为空") @Size(max = 500, message = "状态变更原因不能超过500个字符") String statusReason)
    {
    }

    public record ContactSaveRequest(
            @NotBlank(message = "联系人姓名不能为空") @Size(max = 100, message = "联系人姓名不能超过100个字符") String contactName,
            @Size(max = 100, message = "部门不能超过100个字符") String departmentName,
            @Size(max = 100, message = "职务不能超过100个字符") String positionName,
            @Size(max = 40, message = "手机号码不能超过40个字符") String mobile,
            @Size(max = 40, message = "办公电话不能超过40个字符") String telephone,
            @Size(max = 160, message = "邮箱不能超过160个字符") String email,
            @Size(max = 100, message = "即时通讯账号不能超过100个字符") String wechatOrMessaging,
            @Size(max = 32) String decisionRole,
            @Size(max = 24) String preferredContactMethod,
            Integer isPrimary,
            String contactStatus,
            @Size(max = 1000, message = "备注不能超过1000个字符") String remarks)
    {
    }

    public record AddressSaveRequest(
            @NotBlank(message = "地址名称不能为空") @Size(max = 100, message = "地址名称不能超过100个字符") String addressName,
            @NotBlank(message = "地址类型不能为空") String addressType,
            @Size(max = 8, message = "国家或地区代码不能超过8个字符") String countryCode,
            @Size(max = 80, message = "省份不能超过80个字符") String province,
            @Size(max = 80, message = "城市不能超过80个字符") String city,
            @Size(max = 80, message = "区县不能超过80个字符") String district,
            @Size(max = 24, message = "邮政编码不能超过24个字符") String postalCode,
            @NotBlank(message = "详细地址不能为空") @Size(max = 500, message = "详细地址不能超过500个字符") String addressLine,
            @Size(max = 100, message = "地址联系人不能超过100个字符") String contactName,
            @Size(max = 40, message = "地址联系电话不能超过40个字符") String contactPhone,
            Integer isDefault,
            String addressStatus,
            @Size(max = 500, message = "备注不能超过500个字符") String remarks)
    {
    }
}
