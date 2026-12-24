package com.bory.crm.receivable.vo;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.crm.receivable.domain.CrmCollectionFollowup;

public record CrmCollectionFollowupVO(
        Long id,
        String followupNo,
        Long companyId,
        Long customerId,
        String customerName,
        Long contractId,
        String contractNo,
        String contractName,
        Long receivablePlanId,
        String planNo,
        String erpReceivableId,
        Long ownerEmployeeId,
        String followupType,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime followupAt,
        String contactPerson,
        String followupResult,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime nextFollowupAt,
        String followupStatus,
        String remarks,
        Long createBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createTime,
        Long updateBy,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updateTime,
        Integer version)
{
    public static CrmCollectionFollowupVO from(CrmCollectionFollowup e, String customerName,
            CrmReceivableContractRefVO contract, String planNo)
    {
        if (e == null)
        {
            return null;
        }
        return new CrmCollectionFollowupVO(e.getId(), e.getFollowupNo(), e.getCompanyId(), e.getCustomerId(),
                customerName, e.getContractId(), contract == null ? null : contract.getContractNo(),
                contract == null ? null : contract.getContractName(), e.getReceivablePlanId(), planNo,
                e.getErpReceivableId(), e.getOwnerEmployeeId(), e.getFollowupType(), e.getFollowupAt(),
                e.getContactPerson(), e.getFollowupResult(), e.getNextFollowupAt(), e.getFollowupStatus(),
                e.getRemarks(), e.getCreateBy(), e.getCreateTime(), e.getUpdateBy(), e.getUpdateTime(),
                e.getVersion());
    }
}
