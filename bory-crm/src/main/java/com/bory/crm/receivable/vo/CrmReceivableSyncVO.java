package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmReceivableSync;

public record CrmReceivableSyncVO(
        Long id,
        String sourceSystem,
        Long sourceCompanyId,
        String erpDocumentId,
        String erpDocumentCode,
        Long companyId,
        Long customerId,
        String customerName,
        Long contractId,
        String contractNo,
        String contractName,
        Long receivablePlanId,
        String currencyCode,
        BigDecimal receivableAmount,
        BigDecimal writtenOffAmount,
        BigDecimal outstandingAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate receivableDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate dueDate,
        String erpStatus,
        String syncStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastSyncTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime sourceUpdatedAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmReceivableSyncVO from(CrmReceivableSync e, String customerName,
            CrmReceivableContractRefVO contract)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmReceivableSyncVO(e.getId(), e.getSourceSystem(), e.getSourceCompanyId(), e.getErpDocumentId(),
                e.getErpDocumentCode(), e.getCompanyId(), e.getCustomerId(), customerName, e.getContractId(),
                contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), e.getReceivablePlanId(), e.getCurrencyCode(),
                e.getReceivableAmount(), e.getWrittenOffAmount(), e.getOutstandingAmount(), e.getReceivableDate(),
                e.getDueDate(), e.getErpStatus(), e.getSyncStatus(), e.getLastSyncTime(), e.getSourceUpdatedAt(),
                e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }
}
