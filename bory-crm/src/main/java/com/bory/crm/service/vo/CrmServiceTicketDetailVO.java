package com.bory.crm.service.vo;

import java.util.List;

/**
 * 客户服务单详情：主表 + 问题明细 + 分派记录 + 处理记录 + 客户反馈。
 */
public record CrmServiceTicketDetailVO(
        CrmServiceTicketVO ticket,
        List<CrmServiceTicketItemVO> items,
        List<CrmServiceAssignmentVO> assignments,
        List<CrmServiceProcessVO> processes,
        List<CrmServiceFeedbackVO> feedbacks)
{
    public CrmServiceTicketDetailVO
    {
        items = items == null ? List.of() : List.copyOf(items);
        assignments = assignments == null ? List.of() : List.copyOf(assignments);
        processes = processes == null ? List.of() : List.copyOf(processes);
        feedbacks = feedbacks == null ? List.of() : List.copyOf(feedbacks);
    }
}
