package com.bory.crm.quote.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.quote.domain.CrmQuoteVersion;

/**
 * 销售报价版本 VO（包含明细列表）。
 */
public record CrmQuoteVersionVO(
        Long id,
        Long companyId,
        Long quoteId,
        Integer versionNo,
        String versionCode,
        String currencyCode,
        BigDecimal exchangeRate,
        Integer taxIncluded,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal untaxedAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validFrom,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate validUntil,
        String customerNameSnapshot,
        String contactNameSnapshot,
        String contactPhoneSnapshot,
        String contactEmailSnapshot,
        String shippingAddressSnapshot,
        String paymentTerms,
        String deliveryTerms,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate deliveryDate,
        String warrantyTerms,
        String otherTerms,
        Long quoteFileId,
        String sendMethod,
        String sendRemark,
        String customerFeedback,
        String approvalStatus,
        String versionStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime sentAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime confirmedAt,
        String revisionReason,
        String customerFeedbackRemark,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version,
        List<CrmQuoteItemVO> items)
{
    public static CrmQuoteVersionVO from(CrmQuoteVersion entity)
    {
        return from(entity, List.of());
    }

    public static CrmQuoteVersionVO from(CrmQuoteVersion entity, List<CrmQuoteItemVO> items)
    {
        if (entity == null)
        {
            return null;
        }
        return new CrmQuoteVersionVO(
                entity.getId(),
                entity.getCompanyId(),
                entity.getQuoteId(),
                entity.getVersionNo(),
                entity.getVersionCode(),
                entity.getCurrencyCode(),
                entity.getExchangeRate(),
                entity.getTaxIncluded(),
                entity.getSubtotalAmount(),
                entity.getDiscountAmount(),
                entity.getUntaxedAmount(),
                entity.getTaxAmount(),
                entity.getTotalAmount(),
                entity.getValidFrom(),
                entity.getValidUntil(),
                entity.getCustomerNameSnapshot(),
                entity.getContactNameSnapshot(),
                entity.getContactPhoneSnapshot(),
                entity.getContactEmailSnapshot(),
                entity.getShippingAddressSnapshot(),
                entity.getPaymentTerms(),
                entity.getDeliveryTerms(),
                entity.getDeliveryDate(),
                entity.getWarrantyTerms(),
                entity.getOtherTerms(),
                entity.getQuoteFileId(),
                entity.getSendMethod(),
                entity.getSendRemark(),
                entity.getCustomerFeedback(),
                entity.getApprovalStatus(),
                entity.getVersionStatus(),
                entity.getSubmittedAt(),
                entity.getApprovedAt(),
                entity.getSentAt(),
                entity.getConfirmedAt(),
                entity.getRevisionReason(),
                entity.getCustomerFeedbackRemark(),
                entity.getCreateBy(),
                entity.getCreateTime(),
                entity.getUpdateBy(),
                entity.getUpdateTime(),
                entity.getVersion(),
                items == null ? List.of() : items);
    }
}
