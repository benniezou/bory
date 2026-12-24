package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.dto.CrmQuoteVersionRow;

/**
 * CRM-04 来源报价版本信息/可转金额 VO。
 */
public record CrmContractQuoteVersionVO(
        Long quoteVersionId,
        Long quoteId,
        String quoteNo,
        Integer versionNo,
        String versionCode,
        String versionStatus,
        Long customerId,
        String customerNameSnapshot,
        String currencyCode,
        Integer taxIncluded,
        BigDecimal totalAmount,
        BigDecimal occupiedAmount,
        BigDecimal remainingAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validFrom,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validUntil)
{
    public static CrmContractQuoteVersionVO from(CrmQuoteVersionRow row, BigDecimal occupied, BigDecimal remaining)
    {
        Long customerId = row.getQuoteCustomerId();
        return new CrmContractQuoteVersionVO(
                row.getId(), row.getQuoteId(), row.getQuoteNo(), row.getVersionNo(), row.getVersionCode(),
                row.getVersionStatus(), customerId, row.getCustomerNameSnapshot(), row.getCurrencyCode(),
                row.getTaxIncluded(), row.getTotalAmount(), occupied, remaining, row.getValidFrom(),
                row.getValidUntil());
    }
}
