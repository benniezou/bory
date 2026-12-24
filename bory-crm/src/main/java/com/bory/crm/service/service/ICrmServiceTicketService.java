package com.bory.crm.service.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.crm.service.domain.CrmServiceTicket;
import com.bory.crm.service.dto.CrmServiceDtos;
import com.bory.crm.service.vo.CrmServiceTicketDetailVO;
import com.bory.crm.service.vo.CrmServiceTicketVO;

/**
 * CRM-07 客户服务单服务。
 */
public interface ICrmServiceTicketService
{
    IPage<CrmServiceTicketVO> pageTickets(Page<CrmServiceTicket> page, CrmServiceDtos.Query query);

    CrmServiceTicketDetailVO getTicket(Long id);

    CrmServiceTicketDetailVO createTicket(CrmServiceDtos.SaveRequest request, Long operatorId);

    CrmServiceTicketDetailVO updateTicket(Long id, CrmServiceDtos.SaveRequest request, Long operatorId);

    CrmServiceTicketDetailVO acceptTicket(Long id, CrmServiceDtos.AcceptRequest request, Long operatorId);

    CrmServiceTicketDetailVO assignTicket(Long id, CrmServiceDtos.AssignRequest request, Long operatorId);

    CrmServiceTicketDetailVO addProcess(Long id, CrmServiceDtos.ProcessRequest request, Long operatorId);

    CrmServiceTicketDetailVO resolveTicket(Long id, CrmServiceDtos.ResolveRequest request, Long operatorId);

    CrmServiceTicketDetailVO closeTicket(Long id, CrmServiceDtos.CloseRequest request, Long operatorId);

    CrmServiceTicketDetailVO reopenTicket(Long id, CrmServiceDtos.ReopenRequest request, Long operatorId);

    CrmServiceTicketDetailVO addFeedback(Long id, CrmServiceDtos.FeedbackRequest request, Long operatorId);
}
