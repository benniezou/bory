package com.bory.crm.service.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.service.domain.CrmServiceTicket;

public record CrmServiceTicketVO(
        Long id,
        String ticketNo,
        Long companyId,
        Long customerId,
        String customerName,
        Long contactId,
        String ticketType,
        String problemCategory,
        String ticketTitle,
        String problemDescription,
        String customerRequirement,
        String complaintLevel,
        String problemPriority,
        Long contractId,
        Long productId,
        Long salesOrderId,
        String batchCode,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime customerFeedbackAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime receivedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expectedFinishAt,
        Long responsibleEmployeeId,
        Long deptId,
        String ticketStatus,
        Integer isQualityIssue,
        Long qmsIssueId,
        String erpReturnId,
        String erpRepairId,
        Integer customerConfirmed,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime closedAt,
        Long closedBy,
        String closeReason,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmServiceTicketVO from(CrmServiceTicket e)
    {
        return from(e, null);
    }

    public static CrmServiceTicketVO from(CrmServiceTicket e, String customerName)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmServiceTicketVO(e.getId(), e.getTicketNo(), e.getCompanyId(), e.getCustomerId(), customerName,
                e.getContactId(), e.getTicketType(), e.getProblemCategory(), e.getTicketTitle(),
                e.getProblemDescription(), e.getCustomerRequirement(), e.getComplaintLevel(), e.getProblemPriority(),
                e.getContractId(), e.getProductId(), e.getSalesOrderId(), e.getBatchCode(), e.getCustomerFeedbackAt(),
                e.getReceivedAt(), e.getExpectedFinishAt(), e.getResponsibleEmployeeId(), e.getDeptId(),
                e.getTicketStatus(), e.getIsQualityIssue(), e.getQmsIssueId(), e.getErpReturnId(), e.getErpRepairId(),
                e.getCustomerConfirmed(), e.getClosedAt(), e.getClosedBy(), e.getCloseReason(), e.getRemarks(),
                e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }
}
