package com.bory.crm.quote.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.quote.domain.CrmQuoteItem;

/**
 * 销售报价明细 VO。
 */
public record CrmQuoteItemVO(
        Long id,
        Long companyId,
        Long quoteId,
        Long quoteVersionId,
        Integer lineNo,
        Integer sortOrder,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unitCode,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal discountRate,
        BigDecimal discountAmount,
        BigDecimal taxRate,
        BigDecimal untaxedAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmQuoteItemVO from(CrmQuoteItem entity)
    {
        if (entity == null)
        {
            return null;
        }
        return new CrmQuoteItemVO(
                entity.getId(),
                entity.getCompanyId(),
                entity.getQuoteId(),
                entity.getQuoteVersionId(),
                entity.getLineNo(),
                entity.getSortOrder(),
                entity.getProductId(),
                entity.getProductCode(),
                entity.getProductName(),
                entity.getSpecification(),
                entity.getUnitCode(),
                entity.getQuantity(),
                entity.getUnitPrice(),
                entity.getDiscountRate(),
                entity.getDiscountAmount(),
                entity.getTaxRate(),
                entity.getUntaxedAmount(),
                entity.getTaxAmount(),
                entity.getTotalAmount(),
                entity.getRemarks(),
                entity.getCreateBy(),
                entity.getCreateTime(),
                entity.getUpdateBy(),
                entity.getUpdateTime());
    }
}
