package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.constants.ReceivableConstants;
import com.bory.crm.receivable.domain.CrmReceivablePlan;

public record CrmReceivablePlanVO(
        Long id,
        String planNo,
        Long companyId,
        Long customerId,
        String customerName,
        Long contractId,
        String contractNo,
        String contractName,
        Long contractChangeId,
        Integer installmentNo,
        String installmentName,
        String paymentCondition,
        BigDecimal planRatio,
        String currencyCode,
        BigDecimal planAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate planDate,
        String planStatus,
        String erpReceivableId,
        String erpReceivableCode,
        boolean erpSynced,
        boolean overdue,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmReceivablePlanVO from(CrmReceivablePlan e, String customerName,
            CrmReceivableContractRefVO contract)
    {
        return from(e, customerName, contract, LocalDate.now());
    }

    public static CrmReceivablePlanVO from(CrmReceivablePlan e, String customerName,
            CrmReceivableContractRefVO contract, LocalDate today)
    {
        if (e == null)
        {
            return null;
        }
        boolean synced = isErpSynced(e);
        return new CrmReceivablePlanVO(e.getId(), e.getPlanNo(), e.getCompanyId(), e.getCustomerId(), customerName,
                e.getContractId(), contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), e.getContractChangeId(), e.getInstallmentNo(),
                e.getInstallmentName(), e.getPaymentCondition(), e.getPlanRatio(), e.getCurrencyCode(),
                e.getPlanAmount(), e.getPlanDate(), e.getPlanStatus(), e.getErpReceivableId(),
                e.getErpReceivableCode(), synced, isOverdue(e, today), e.getRemarks(), e.getCreateBy(),
                e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }

    public static boolean isErpSynced(CrmReceivablePlan e)
    {
        if (e == null)
        {
            return false;
        }
        String erpId = e.getErpReceivableId();
        String erpCode = e.getErpReceivableCode();
        return (erpId != null && !erpId.isBlank()) || (erpCode != null && !erpCode.isBlank());
    }

    public static boolean isOverdue(CrmReceivablePlan e, LocalDate today)
    {
        if (e == null || e.getPlanDate() == null || today == null)
        {
            return false;
        }
        String status = e.getPlanStatus();
        if (!ReceivableConstants.PLAN_STATUS_DRAFT.equals(status)
                && !ReceivableConstants.PLAN_STATUS_ACTIVE.equals(status))
        {
            return false;
        }
        return e.getPlanDate().isBefore(today);
    }
}
