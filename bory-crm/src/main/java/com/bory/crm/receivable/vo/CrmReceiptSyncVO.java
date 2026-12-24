package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmReceiptSync;

public record CrmReceiptSyncVO(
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
        String currencyCode,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate receiptDate,
        BigDecimal receiptAmount,
        BigDecimal allocatedAmount,
        BigDecimal unallocatedAmount,
        String erpStatus,
        String writeoffStatus,
        String syncStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastSyncTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime sourceUpdatedAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmReceiptSyncVO from(CrmReceiptSync e, String customerName, CrmReceivableContractRefVO contract)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmReceiptSyncVO(e.getId(), e.getSourceSystem(), e.getSourceCompanyId(), e.getErpDocumentId(),
                e.getErpDocumentCode(), e.getCompanyId(), e.getCustomerId(), customerName, e.getContractId(),
                contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), e.getCurrencyCode(), e.getReceiptDate(),
                e.getReceiptAmount(), e.getAllocatedAmount(), e.getUnallocatedAmount(), e.getErpStatus(),
                e.getWriteoffStatus(), e.getSyncStatus(), e.getLastSyncTime(), e.getSourceUpdatedAt(),
                e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }
}
