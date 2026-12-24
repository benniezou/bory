package com.bory.crm.invoice.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.invoice.domain.CrmInvoiceSync;

/**
 * ERP 发票同步记录只读 VO，原发票/红字发票关系与 ERP 发票状态按 DDL 字段直接返回。
 */
public record CrmInvoiceSyncVO(
        Long id,
        String sourceSystem,
        Long sourceCompanyId,
        String erpDocumentId,
        String erpDocumentCode,
        String invoiceNumber,
        String invoiceCode,
        Long companyId,
        Long customerId,
        Long contractId,
        Long applicationId,
        String originalErpInvoiceId,
        String redErpInvoiceId,
        String invoiceType,
        String invoiceDirection,
        String customerNameSnapshot,
        String taxpayerNoSnapshot,
        String currencyCode,
        BigDecimal untaxedAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate invoiceDate,
        String invoiceStatus,
        String redReason,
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
    public static CrmInvoiceSyncVO from(CrmInvoiceSync e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmInvoiceSyncVO(e.getId(), e.getSourceSystem(), e.getSourceCompanyId(), e.getErpDocumentId(),
                e.getErpDocumentCode(), e.getInvoiceNumber(), e.getInvoiceCode(), e.getCompanyId(), e.getCustomerId(),
                e.getContractId(), e.getApplicationId(), e.getOriginalErpInvoiceId(), e.getRedErpInvoiceId(),
                e.getInvoiceType(), e.getInvoiceDirection(), e.getCustomerNameSnapshot(), e.getTaxpayerNoSnapshot(),
                e.getCurrencyCode(), e.getUntaxedAmount(), e.getTaxAmount(), e.getTotalAmount(), e.getInvoiceDate(),
                e.getInvoiceStatus(), e.getRedReason(), e.getErpStatus(), e.getSyncStatus(), e.getLastSyncTime(),
                e.getSourceUpdatedAt(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(),
                e.getVersion());
    }
}
