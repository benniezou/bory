package com.bory.crm.contract.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.contract.domain.CrmContractChange;

/**
 * CRM-04 合同变更列表项 VO（不含变更明细）。
 */
public record CrmContractChangeListVO(
        Long id,
        Long companyId,
        String changeNo,
        Long contractId,
        Integer changeSeq,
        String changeType,
        String changeTitle,
        String changeReason,
        Integer contractVersionBefore,
        Integer contractVersionAfter,
        BigDecimal oldAmount,
        BigDecimal newAmount,
        String oldCurrencyCode,
        String newCurrencyCode,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate effectiveDate,
        String changeStatus,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
        Long appliedBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime appliedAt,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmContractChangeListVO from(CrmContractChange c)
    {
        return new CrmContractChangeListVO(
                c.getId(), c.getCompanyId(), c.getChangeNo(), c.getContractId(), c.getChangeSeq(), c.getChangeType(),
                c.getChangeTitle(), c.getChangeReason(), c.getContractVersionBefore(), c.getContractVersionAfter(),
                c.getOldAmount(), c.getNewAmount(), c.getOldCurrencyCode(), c.getNewCurrencyCode(),
                c.getEffectiveDate(), c.getChangeStatus(), c.getSubmittedAt(), c.getApprovedAt(), c.getAppliedBy(),
                c.getAppliedAt(), c.getRemarks(), c.getCreateBy(), c.getCreateTime(), c.getUpdateBy(),
                c.getUpdateTime(), c.getVersion());
    }
}
