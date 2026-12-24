package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.domain.CrmContractItem;

/**
 * CRM-04 合同明细 VO。
 */
public record CrmContractItemVO(
        Long id,
        Long companyId,
        Long contractId,
        Integer lineNo,
        Long sourceQuoteItemId,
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
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate deliveryDate,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmContractItemVO from(CrmContractItem item)
    {
        return new CrmContractItemVO(
                item.getId(), item.getCompanyId(), item.getContractId(), item.getLineNo(), item.getSourceQuoteItemId(),
                item.getProductId(), item.getProductCode(), item.getProductName(), item.getSpecification(),
                item.getUnitCode(), item.getQuantity(), item.getUnitPrice(), item.getDiscountRate(),
                item.getDiscountAmount(), item.getTaxRate(), item.getUntaxedAmount(), item.getTaxAmount(),
                item.getTotalAmount(), item.getDeliveryDate(), item.getRemarks(), item.getCreateBy(),
                item.getCreateTime(), item.getUpdateBy(), item.getUpdateTime());
    }
}
