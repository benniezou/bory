package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.domain.CrmContract;
import com.bory.crm.contract.domain.CrmContractItem;

/**
 * CRM-04 合同详情 VO（头部字段 + 明细 + 审批记录 + 变更历史 + 来源报价版本信息）。
 */
public record CrmContractDetailVO(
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
        Integer version,
        List<CrmContractItemVO> items,
        List<CrmContractApprovalVO> approvals,
        List<CrmContractChangeListVO> changes,
        CrmContractQuoteVersionVO sourceQuoteVersion)
{
    public static CrmContractDetailVO from(CrmContract c, List<CrmContractItem> itemEntities,
            List<CrmContractApprovalVO> approvals, List<CrmContractChangeListVO> changes,
            CrmContractQuoteVersionVO sourceQuoteVersion)
    {
        List<CrmContractItemVO> items = itemEntities == null ? List.of()
                : itemEntities.stream().map(CrmContractItemVO::from).toList();
        return new CrmContractDetailVO(
                c.getId(), c.getContractNo(), c.getContractName(), c.getContractType(), c.getCompanyId(),
                c.getDeptId(), c.getOwnerEmployeeId(), c.getCustomerId(), c.getContactId(), c.getSourceQuoteId(),
                c.getSourceQuoteVersionId(), c.getSellerNameSnapshot(), c.getCustomerNameSnapshot(),
                c.getCustomerContactNameSnapshot(), c.getCustomerTaxpayerNoSnapshot(), c.getCurrencyCode(),
                c.getExchangeRate(), c.getTaxIncluded(), c.getOriginalAmount(), c.getCurrentAmount(),
                c.getContractVersion(), c.getSignedContractFileId(), c.getSignedDate(), c.getEffectiveDate(),
                c.getExpiryDate(), c.getDeliveryDate(), c.getPaymentTerms(), c.getDeliveryTerms(),
                c.getWarrantyTerms(), c.getOtherTerms(), c.getContractStatus(), c.getSignedAt(), c.getCompletedAt(),
                c.getTerminatedAt(), c.getTerminationReason(), c.getLastChangeNo(), c.getRemarks(), c.getCreateBy(),
                c.getCreateTime(), c.getUpdateBy(), c.getUpdateTime(), c.getVersion(),
                items, approvals == null ? List.of() : approvals, changes == null ? List.of() : changes,
                sourceQuoteVersion);
    }
}
