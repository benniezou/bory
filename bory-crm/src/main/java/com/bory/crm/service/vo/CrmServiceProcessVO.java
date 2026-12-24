package com.bory.crm.service.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.service.domain.CrmServiceProcess;

public record CrmServiceProcessVO(
        Long id,
        Long companyId,
        Long ticketId,
        Integer processNo,
        String processType,
        String processTitle,
        String processContent,
        String investigationResult,
        String solutionContent,
        Integer isCustomerVisible,
        Long processEmployeeId,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime processAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmServiceProcessVO from(CrmServiceProcess e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmServiceProcessVO(e.getId(), e.getCompanyId(), e.getTicketId(), e.getProcessNo(),
                e.getProcessType(), e.getProcessTitle(), e.getProcessContent(), e.getInvestigationResult(),
                e.getSolutionContent(), e.getIsCustomerVisible(), e.getProcessEmployeeId(), e.getProcessAt(),
                e.getNextFollowupAt(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime());
    }
}
