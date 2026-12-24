package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmReceivablePlan;

public record CrmOverdueReceivableVO(
        Long id,
        String planNo,
        Long companyId,
        Long customerId,
        String customerName,
        Long contractId,
        String contractNo,
        String contractName,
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
        long overdueDays,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmOverdueReceivableVO from(CrmReceivablePlan e, String customerName,
            CrmReceivableContractRefVO contract, LocalDate today)
    {
        if (e == null)
        {
            return null;
        }
        long overdueDays = 0L;
        if (e.getPlanDate() != null && today != null && e.getPlanDate().isBefore(today))
        {
            overdueDays = ChronoUnit.DAYS.between(e.getPlanDate(), today);
        }
        return new CrmOverdueReceivableVO(e.getId(), e.getPlanNo(), e.getCompanyId(), e.getCustomerId(), customerName,
                e.getContractId(), contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), e.getInstallmentNo(), e.getInstallmentName(),
                e.getPaymentCondition(), e.getPlanRatio(), e.getCurrencyCode(), e.getPlanAmount(), e.getPlanDate(),
                e.getPlanStatus(), e.getErpReceivableId(), e.getErpReceivableCode(), overdueDays, e.getRemarks(),
                e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }
}
