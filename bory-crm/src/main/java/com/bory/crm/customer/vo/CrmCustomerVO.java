package com.bory.crm.customer.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.common.annotation.Sensitive;
import com.bory.common.enums.DesensitizedType;
import com.bory.crm.customer.domain.CrmCustomer;

public record CrmCustomerVO(
        Long id,
        String customerCode,
        String customerName,
        String customerShortName,
        String customerType,
        String customerSource,
        String customerCategory,
        String customerLevel,
        String industryCode,
        Long parentCustomerId,
        String countryCode,
        String website,
        @Sensitive(desensitizedType = DesensitizedType.TELEPHONE) String mainPhone,
        @Sensitive(desensitizedType = DesensitizedType.EMAIL) String mainEmail,
        @Sensitive(desensitizedType = DesensitizedType.TAXPAYER_NO) String taxpayerNo,
        @Sensitive(desensitizedType = DesensitizedType.REGISTRATION_NO) String registrationNo,
        String legalRepresentative,
        Long companyId,
        Long deptId,
        Long ownerEmployeeId,
        BigDecimal creditLimit,
        String creditCurrencyCode,
        String paymentTermCode,
        String customerStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime statusChangedAt,
        String statusReason,
        Integer isKeyCustomer,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate firstBusinessDate,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastActivityAt,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmCustomerVO from(CrmCustomer e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmCustomerVO(e.getId(), e.getCustomerCode(), e.getCustomerName(), e.getCustomerShortName(),
                e.getCustomerType(), e.getCustomerSource(), e.getCustomerCategory(), e.getCustomerLevel(),
                e.getIndustryCode(), e.getParentCustomerId(), e.getCountryCode(), e.getWebsite(), e.getMainPhone(),
                e.getMainEmail(), e.getTaxpayerNo(), e.getRegistrationNo(), e.getLegalRepresentative(),
                e.getCompanyId(), e.getDeptId(), e.getOwnerEmployeeId(), e.getCreditLimit(), e.getCreditCurrencyCode(),
                e.getPaymentTermCode(), e.getCustomerStatus(), e.getStatusChangedAt(), e.getStatusReason(),
                e.getIsKeyCustomer(), e.getFirstBusinessDate(), e.getLastActivityAt(), e.getRemarks(),
                e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }
}
