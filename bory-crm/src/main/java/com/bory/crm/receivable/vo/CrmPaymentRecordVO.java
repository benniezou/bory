package com.bory.crm.receivable.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmPaymentRecord;

public record CrmPaymentRecordVO(
        Long id,
        String paymentNo,
        Long companyId,
        Long customerId,
        String customerName,
        Long contractId,
        String contractNo,
        String contractName,
        Long receivablePlanId,
        String planNo,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate paymentDate,
        BigDecimal paymentAmount,
        String currencyCode,
        String payerName,
        String paymentReference,
        String paymentMethod,
        String paymentStatus,
        String erpReceiptId,
        String verificationRemark,
        Long submittedBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
        Long verifiedBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime verifiedAt,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmPaymentRecordVO from(CrmPaymentRecord e, String customerName,
            CrmReceivableContractRefVO contract, String planNo)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmPaymentRecordVO(e.getId(), e.getPaymentNo(), e.getCompanyId(), e.getCustomerId(), customerName,
                e.getContractId(), contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), e.getReceivablePlanId(), planNo,
                e.getPaymentDate(), e.getPaymentAmount(), e.getCurrencyCode(), e.getPayerName(),
                e.getPaymentReference(), e.getPaymentMethod(), e.getPaymentStatus(), e.getErpReceiptId(),
                e.getVerificationRemark(), e.getSubmittedBy(), e.getSubmittedAt(), e.getVerifiedBy(),
                e.getVerifiedAt(), e.getRemarks(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(),
                e.getUpdateTime(), e.getVersion());
    }
}
