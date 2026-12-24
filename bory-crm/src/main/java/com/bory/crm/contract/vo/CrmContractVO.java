package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.domain.CrmContract;

/**
 * CRM-04 合同列表/头部 VO。
 */
public record CrmContractVO(
        Long id,
        String contractNo,
        String contractName,
        String contractType,
        Long companyId,
        Long deptId,
        Long ownerEmployeeId,
        Long customerId,
        Long contactId,
        Long sourceQuoteId,
        Long sourceQuoteVersionId,
        String sellerNameSnapshot,
        String customerNameSnapshot,
        String customerContactNameSnapshot,
        String customerTaxpayerNoSnapshot,
        String currencyCode,
        BigDecimal exchangeRate,
        Integer taxIncluded,
        BigDecimal originalAmount,
        BigDecimal currentAmount,
        Integer contractVersion,
        Long signedContractFileId,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate signedDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate effectiveDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate expiryDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate deliveryDate,
        String paymentTerms,
        String deliveryTerms,
        String warrantyTerms,
        String otherTerms,
        String contractStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime signedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime terminatedAt,
        String terminationReason,
        Integer lastChangeNo,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmContractVO from(CrmContract c)
    {
        return new CrmContractVO(
                c.getId(), c.getContractNo(), c.getContractName(), c.getContractType(), c.getCompanyId(),
                c.getDeptId(), c.getOwnerEmployeeId(), c.getCustomerId(), c.getContactId(), c.getSourceQuoteId(),
                c.getSourceQuoteVersionId(), c.getSellerNameSnapshot(), c.getCustomerNameSnapshot(),
                c.getCustomerContactNameSnapshot(), c.getCustomerTaxpayerNoSnapshot(), c.getCurrencyCode(),
                c.getExchangeRate(), c.getTaxIncluded(), c.getOriginalAmount(), c.getCurrentAmount(),
                c.getContractVersion(), c.getSignedContractFileId(), c.getSignedDate(), c.getEffectiveDate(),
                c.getExpiryDate(), c.getDeliveryDate(), c.getPaymentTerms(), c.getDeliveryTerms(),
                c.getWarrantyTerms(), c.getOtherTerms(), c.getContractStatus(), c.getSignedAt(), c.getCompletedAt(),
                c.getTerminatedAt(), c.getTerminationReason(), c.getLastChangeNo(), c.getRemarks(), c.getCreateBy(),
                c.getCreateTime(), c.getUpdateBy(), c.getUpdateTime(), c.getVersion());
    }
}
