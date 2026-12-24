package com.bory.crm.quote.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.quote.domain.CrmQuote;
import com.bory.crm.quote.domain.CrmQuoteVersion;

/**
 * 销售报价列表/基本信息 VO。
 */
public record CrmQuoteVO(
        Long id,
        String quoteNo,
        Long companyId,
        Long deptId,
        Long ownerEmployeeId,
        Long customerId,
        String customerName,
        Long contactId,
        Integer currentVersionNo,
        String quoteStatus,
        Long sourceActivityId,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime convertContractTime,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version,
        Long currentVersionId,
        String currentVersionCode,
        String currentVersionStatus,
        String currentCustomerFeedback,
        String currentApprovalStatus,
        String currentCurrencyCode,
        BigDecimal currentTotalAmount,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate currentValidUntil)
{
    public static CrmQuoteVO from(CrmQuote entity, String customerName)
    {
        return from(entity, customerName, null);
    }

    public static CrmQuoteVO from(CrmQuote entity, String customerName, CrmQuoteVersion currentVersion)
    {
        if (entity == null)
        {
            return null;
        }
        return new CrmQuoteVO(
                entity.getId(),
                entity.getQuoteNo(),
                entity.getCompanyId(),
                entity.getDeptId(),
                entity.getOwnerEmployeeId(),
                entity.getCustomerId(),
                customerName,
                entity.getContactId(),
                entity.getCurrentVersionNo(),
                entity.getQuoteStatus(),
                entity.getSourceActivityId(),
                entity.getConvertContractTime(),
                entity.getRemarks(),
                entity.getCreateBy(),
                entity.getCreateTime(),
                entity.getUpdateBy(),
                entity.getUpdateTime(),
                entity.getVersion(),
                currentVersion == null ? null : currentVersion.getId(),
                currentVersion == null ? null : currentVersion.getVersionCode(),
                currentVersion == null ? null : currentVersion.getVersionStatus(),
                currentVersion == null ? null : currentVersion.getCustomerFeedback(),
                currentVersion == null ? null : currentVersion.getApprovalStatus(),
                currentVersion == null ? null : currentVersion.getCurrencyCode(),
                currentVersion == null ? null : currentVersion.getTotalAmount(),
                currentVersion == null ? null : currentVersion.getValidUntil());
    }
}
