package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmReceiptAllocationSync;

public record CrmReceiptAllocationSyncVO(
        Long id,
        String sourceSystem,
        Long sourceCompanyId,
        String erpDocumentId,
        String erpReceiptId,
        String erpReceiptItemId,
        String erpReceivableId,
        String erpReceivableItemId,
        Long receiptSyncId,
        Long receivableSyncId,
        Long companyId,
        Long customerId,
        String customerName,
        String currencyCode,
        BigDecimal allocatedAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate allocationDate,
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
    public static CrmReceiptAllocationSyncVO from(CrmReceiptAllocationSync e, String customerName)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmReceiptAllocationSyncVO(e.getId(), e.getSourceSystem(), e.getSourceCompanyId(),
                e.getErpDocumentId(), e.getErpReceiptId(), e.getErpReceiptItemId(), e.getErpReceivableId(),
                e.getErpReceivableItemId(), e.getReceiptSyncId(), e.getReceivableSyncId(), e.getCompanyId(),
                e.getCustomerId(), customerName, e.getCurrencyCode(), e.getAllocatedAmount(), e.getAllocationDate(),
                e.getErpStatus(), e.getSyncStatus(), e.getLastSyncTime(), e.getSourceUpdatedAt(), e.getCreateBy(),
                e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(), e.getVersion());
    }
}
