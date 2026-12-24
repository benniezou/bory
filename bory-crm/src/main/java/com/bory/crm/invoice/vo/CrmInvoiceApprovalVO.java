package com.bory.crm.invoice.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.invoice.domain.CrmInvoiceApproval;

public record CrmInvoiceApprovalVO(
        Long id,
        Long companyId,
        Long applicationId,
        Integer approvalRound,
        Integer approvalLevel,
        String approvalAction,
        Long approverEmployeeId,
        String approvalComment,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvalAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmInvoiceApprovalVO from(CrmInvoiceApproval e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmInvoiceApprovalVO(e.getId(), e.getCompanyId(), e.getApplicationId(), e.getApprovalRound(),
                e.getApprovalLevel(), e.getApprovalAction(), e.getApproverEmployeeId(), e.getApprovalComment(),
                e.getApprovalAt(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime());
    }
}
