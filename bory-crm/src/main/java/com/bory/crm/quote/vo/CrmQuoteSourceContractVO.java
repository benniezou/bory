package com.bory.crm.quote.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * 报价版本来源合同摘要 VO（只读查询 crm_contract）。
 */
public record CrmQuoteSourceContractVO(
        Long id,
        String contractNo,
        String contractName,
        String contractStatus,
        String currencyCode,
        Integer taxIncluded,
        BigDecimal originalAmount,
        BigDecimal currentAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate signedDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate effectiveDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate expiryDate,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime)
{
}
