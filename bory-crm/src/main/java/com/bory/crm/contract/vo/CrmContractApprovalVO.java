package com.bory.crm.contract.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.domain.CrmContractApproval;

/**
 * CRM-04 合同审批记录 VO。
 */
public record CrmContractApprovalVO(
        Long id,
        Long companyId,
        Long contractId,
        Long changeId,
        Integer approvalRound,
        String approvalAction,
        Integer approvalLevel,
        Long approverEmployeeId,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvalAt,
        String approvalComment,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime)
{
    public static CrmContractApprovalVO from(CrmContractApproval approval)
    {
        return new CrmContractApprovalVO(
                approval.getId(), approval.getCompanyId(), approval.getContractId(), approval.getChangeId(),
                approval.getApprovalRound(), approval.getApprovalAction(), approval.getApprovalLevel(),
                approval.getApproverEmployeeId(), approval.getApprovalAt(), approval.getApprovalComment(),
                approval.getCreateBy(), approval.getCreateTime());
    }
}
