package com.bory.crm.quote.vo;

import java.math.BigDecimal;

/**
 * 报价版本可转合同金额 VO。
 */
public record CrmQuoteConvertibleVO(
        Long versionId,
        Long quoteId,
        Long companyId,
        String currencyCode,
        String versionStatus,
        BigDecimal confirmedAmount,
        BigDecimal occupiedAmount,
        BigDecimal remainingAmount)
{
}
