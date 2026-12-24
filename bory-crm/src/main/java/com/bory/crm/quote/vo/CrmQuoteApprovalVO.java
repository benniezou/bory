package com.bory.crm.quote.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.quote.domain.CrmQuoteApproval;

/**
 * 销售报价审批记录 VO。
 */
public record CrmQuoteApprovalVO(
        Long id,
        Long companyId,
        Long quoteId,
        Long quoteVersionId,
        Integer approvalRound,
        String approvalAction,
        Integer approvalLevel,
        Long approverEmployeeId,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvalAt,
        String approvalComment,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime)
{
    public static CrmQuoteApprovalVO from(CrmQuoteApproval entity)
    {
        if (entity == null)
        {
            return null;
        }
        return new CrmQuoteApprovalVO(
                entity.getId(),
                entity.getCompanyId(),
                entity.getQuoteId(),
                entity.getQuoteVersionId(),
                entity.getApprovalRound(),
                entity.getApprovalAction(),
                entity.getApprovalLevel(),
                entity.getApproverEmployeeId(),
                entity.getApprovalAt(),
                entity.getApprovalComment(),
                entity.getCreateBy(),
                entity.getCreateTime());
    }
}
