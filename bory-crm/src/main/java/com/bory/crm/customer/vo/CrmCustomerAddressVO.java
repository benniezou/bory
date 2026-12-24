package com.bory.crm.customer.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.customer.domain.CrmCustomerAddress;

public record CrmCustomerAddressVO(
        Long id,
        Long companyId,
        Long customerId,
        String addressName,
        String addressType,
        String countryCode,
        String province,
        String city,
        String district,
        String postalCode,
        String addressLine,
        String contactName,
        String contactPhone,
        Integer isDefault,
        String addressStatus,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmCustomerAddressVO from(CrmCustomerAddress e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmCustomerAddressVO(e.getId(), e.getCompanyId(), e.getCustomerId(), e.getAddressName(),
                e.getAddressType(), e.getCountryCode(), e.getProvince(), e.getCity(), e.getDistrict(),
                e.getPostalCode(), e.getAddressLine(), e.getContactName(), e.getContactPhone(), e.getIsDefault(),
                e.getAddressStatus(), e.getRemarks(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(),
                e.getUpdateTime());
    }
}
