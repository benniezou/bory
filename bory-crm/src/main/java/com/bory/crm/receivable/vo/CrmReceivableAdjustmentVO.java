package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmReceivablePlan;
import com.bory.crm.receivable.domain.CrmReceivablePlanAdjustment;

public record CrmReceivableAdjustmentVO(
        Long id,
        String adjustmentNo,
        Long companyId,
        Long receivablePlanId,
        String planNo,
        Long contractId,
        String contractNo,
        String contractName,
        Long customerId,
        String customerName,
        Long contractChangeId,
        BigDecimal beforeAmount,
        BigDecimal afterAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate beforeDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate afterDate,
        String adjustReason,
        String adjustStatus,
        Long approvedBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
        Long appliedBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime appliedAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmReceivableAdjustmentVO from(CrmReceivablePlanAdjustment e, CrmReceivablePlan plan,
            CrmReceivableContractRefVO contract, String customerName)
    {
        if (e == null)
        {
            return null;
        }
        Long customerId = plan != null ? plan.getCustomerId()
                : (contract != null ? contract.getCustomerId() : null);
        return new CrmReceivableAdjustmentVO(e.getId(), e.getAdjustmentNo(), e.getCompanyId(),
                e.getReceivablePlanId(), plan == null ? null : plan.getPlanNo(), e.getContractId(),
                contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), customerId, customerName,
                e.getContractChangeId(), e.getBeforeAmount(), e.getAfterAmount(), e.getBeforeDate(), e.getAfterDate(),
                e.getAdjustReason(), e.getAdjustStatus(), e.getApprovedBy(), e.getApprovedAt(), e.getAppliedBy(),
                e.getAppliedAt(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(),
                e.getVersion());
    }
}
