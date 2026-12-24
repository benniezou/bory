package com.bory.crm.service.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.service.domain.CrmServiceFeedback;

public record CrmServiceFeedbackVO(
        Long id,
        Long companyId,
        Long ticketId,
        Integer feedbackNo,
        Integer customerConfirmed,
        Integer satisfactionScore,
        String satisfactionLevel,
        String feedbackContent,
        Long feedbackContactId,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime feedbackAt,
        Integer needFollowup,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime followupAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmServiceFeedbackVO from(CrmServiceFeedback e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmServiceFeedbackVO(e.getId(), e.getCompanyId(), e.getTicketId(), e.getFeedbackNo(),
                e.getCustomerConfirmed(), e.getSatisfactionScore(), e.getSatisfactionLevel(), e.getFeedbackContent(),
                e.getFeedbackContactId(), e.getFeedbackAt(), e.getNeedFollowup(), e.getFollowupAt(), e.getCreateBy(),
                e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime());
    }
}
