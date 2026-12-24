package com.bory.crm.invoice.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.invoice.domain.CrmInvoiceApplicationItem;

public record CrmInvoiceApplicationItemVO(
        Long id,
        Long companyId,
        Long applicationId,
        Integer lineNo,
        Long productId,
        String productCode,
        String productName,
        String specification,
        String unitCode,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal untaxedAmount,
        BigDecimal taxRate,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String invoiceItemCategory,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime)
{
    public static CrmInvoiceApplicationItemVO from(CrmInvoiceApplicationItem e)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmInvoiceApplicationItemVO(e.getId(), e.getCompanyId(), e.getApplicationId(), e.getLineNo(),
                e.getProductId(), e.getProductCode(), e.getProductName(), e.getSpecification(), e.getUnitCode(),
                e.getQuantity(), e.getUnitPrice(), e.getUntaxedAmount(), e.getTaxRate(), e.getTaxAmount(),
                e.getTotalAmount(), e.getInvoiceItemCategory(), e.getRemarks(), e.getCreateBy(), e.getCreateTime(),
                e.getUpdateBy(), e.getUpdateTime());
    }
}
