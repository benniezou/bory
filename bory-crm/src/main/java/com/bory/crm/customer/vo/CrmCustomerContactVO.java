package com.bory.crm.customer.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.common.annotation.Sensitive;
import com.bory.common.enums.DesensitizedType;
import com.bory.crm.customer.domain.CrmCustomerContact;

public record CrmCustomerContactVO(
        Long id,
        Long companyId,
        Long customerId,
        String contactName,
        String departmentName,
        String positionName,
        @Sensitive(desensitizedType = DesensitizedType.PHONE) String mobile,
        @Sensitive(desensitizedType = DesensitizedType.TELEPHONE) String telephone,
        @Sensitive(desensitizedType = DesensitizedType.EMAIL) String email,
        String wechatOrMessaging,
        String decisionRole,
        String preferredContactMethod,
        Integer isPrimary,
        String contactStatus,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmCustomerContactVO from(CrmCustomerContact e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmCustomerContactVO(e.getId(), e.getCompanyId(), e.getCustomerId(), e.getContactName(),
                e.getDepartmentName(), e.getPositionName(), e.getMobile(), e.getTelephone(), e.getEmail(),
                e.getWechatOrMessaging(), e.getDecisionRole(), e.getPreferredContactMethod(), e.getIsPrimary(),
                e.getContactStatus(), e.getRemarks(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(),
                e.getUpdateTime());
    }
}
