package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.domain.CrmContractChangeItem;

/**
 * CRM-04 合同变更明细 VO（含变更前后快照）。
 */
public record CrmContractChangeItemVO(
        Long id,
        Long companyId,
        Long changeId,
        Long contractItemId,
        String changeAction,
        Integer lineNo,
        Long oldProductId,
        Long newProductId,
        String oldProductCode,
        String newProductCode,
        String oldProductName,
        String newProductName,
        String oldSpecification,
        String newSpecification,
        String oldUnitCode,
        String newUnitCode,
        BigDecimal oldQuantity,
        BigDecimal newQuantity,
        BigDecimal oldUnitPrice,
        BigDecimal newUnitPrice,
        BigDecimal oldDiscountRate,
        BigDecimal newDiscountRate,
        BigDecimal oldDiscountAmount,
        BigDecimal newDiscountAmount,
        BigDecimal oldTaxRate,
        BigDecimal newTaxRate,
        BigDecimal oldUntaxedAmount,
        BigDecimal newUntaxedAmount,
        BigDecimal oldTaxAmount,
        BigDecimal newTaxAmount,
        BigDecimal oldTotalAmount,
        BigDecimal newTotalAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate oldDeliveryDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate newDeliveryDate,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime)
{
    public static CrmContractChangeItemVO from(CrmContractChangeItem i)
    {
        return new CrmContractChangeItemVO(
                i.getId(), i.getCompanyId(), i.getChangeId(), i.getContractItemId(), i.getChangeAction(),
                i.getLineNo(), i.getOldProductId(), i.getNewProductId(), i.getOldProductCode(), i.getNewProductCode(),
                i.getOldProductName(), i.getNewProductName(), i.getOldSpecification(), i.getNewSpecification(),
                i.getOldUnitCode(), i.getNewUnitCode(), i.getOldQuantity(), i.getNewQuantity(), i.getOldUnitPrice(),
                i.getNewUnitPrice(), i.getOldDiscountRate(), i.getNewDiscountRate(), i.getOldDiscountAmount(),
                i.getNewDiscountAmount(), i.getOldTaxRate(), i.getNewTaxRate(), i.getOldUntaxedAmount(),
                i.getNewUntaxedAmount(), i.getOldTaxAmount(), i.getNewTaxAmount(), i.getOldTotalAmount(),
                i.getNewTotalAmount(), i.getOldDeliveryDate(), i.getNewDeliveryDate(), i.getRemarks(),
                i.getCreateBy(), i.getCreateTime());
    }
}
