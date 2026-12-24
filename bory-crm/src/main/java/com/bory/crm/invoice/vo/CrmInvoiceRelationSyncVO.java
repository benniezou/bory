package com.bory.crm.invoice.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.invoice.domain.CrmInvoiceRelationSync;

/**
 * 发票业务关联同步只读 VO。
 */
public record CrmInvoiceRelationSyncVO(
        Long id,
        String sourceSystem,
        Long sourceCompanyId,
        String erpDocumentId,
        Long invoiceSyncId,
        String erpInvoiceId,
        String erpInvoiceItemId,
        String erpReceivableId,
        String erpReceivableItemId,
        Long contractId,
        Long receivablePlanId,
        Long companyId,
        Long customerId,
        String currencyCode,
        BigDecimal relationAmount,
        String syncStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastSyncTime,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime sourceUpdatedAt,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmInvoiceRelationSyncVO from(CrmInvoiceRelationSync e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmInvoiceRelationSyncVO(e.getId(), e.getSourceSystem(), e.getSourceCompanyId(),
                e.getErpDocumentId(), e.getInvoiceSyncId(), e.getErpInvoiceId(), e.getErpInvoiceItemId(),
                e.getErpReceivableId(), e.getErpReceivableItemId(), e.getContractId(), e.getReceivablePlanId(),
                e.getCompanyId(), e.getCustomerId(), e.getCurrencyCode(), e.getRelationAmount(), e.getSyncStatus(),
                e.getLastSyncTime(), e.getSourceUpdatedAt(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(),
                e.getUpdateTime(), e.getVersion());
    }
}
