package com.bory.scm.supplier.allocation.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationItem;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicy;
import com.bory.scm.supplier.allocation.domain.ScmSupplierPurchaseAllocationPolicyVersion;

public final class ScmSupplierAllocationVOs
{
    private ScmSupplierAllocationVOs()
    {
    }

    public record PolicyVO(Long id, String policyCode, String policyName, String allocationScope,
            String allocationMethod, String allocationStatus, Long currentVersionId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt, String description,
            Long createdBy, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static PolicyVO from(ScmSupplierPurchaseAllocationPolicy policy)
        {
            return new PolicyVO(policy.getId(), policy.getPolicyCode(), policy.getPolicyName(),
                    policy.getAllocationScope(), policy.getAllocationMethod(),
                    policy.getAllocationStatus(), policy.getCurrentVersionId(), policy.getEffectiveAt(),
                    policy.getExpireAt(), policy.getDescription(), policy.getCreatedBy(),
                    policy.getCreatedAt());
        }
    }

    public record PolicyVersionVO(Long id, Long policyId, Integer versionNo, String allocationMethod,
            String allocationScope, String allocationSnapshot, String snapshotSchemaVersion,
            String snapshotDigest, String versionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt, Long approvedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static PolicyVersionVO from(ScmSupplierPurchaseAllocationPolicyVersion version)
        {
            return new PolicyVersionVO(version.getId(), version.getPolicyId(), version.getVersionNo(),
                    version.getAllocationMethod(), version.getAllocationScope(),
                    version.getAllocationSnapshot(), version.getSnapshotSchemaVersion(),
                    version.getSnapshotDigest(), version.getVersionStatus(), version.getEffectiveAt(),
                    version.getExpireAt(), version.getApprovedBy(), version.getApprovedAt(),
                    version.getCreatedAt());
        }
    }

    public record AllocationItemVO(Long id, Long policyVersionId, String scopeType, Long supplierId,
            Long materialId, Long materialCategoryId, Long supplyQualificationId, Long sourceId,
            Long sourceSiteId, Long receiveLocationId, String businessScopeCode, String scopeKey,
            BigDecimal targetPercentage, BigDecimal minimumPercentage, BigDecimal maximumPercentage,
            BigDecimal targetQuantity, BigDecimal targetAmount, Integer priority, String itemStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static AllocationItemVO from(ScmSupplierPurchaseAllocationItem item)
        {
            return new AllocationItemVO(item.getId(), item.getPolicyVersionId(), item.getScopeType(),
                    item.getSupplierId(), item.getMaterialId(), item.getMaterialCategoryId(),
                    item.getSupplyQualificationId(), item.getSourceId(), item.getSourceSiteId(),
                    item.getReceiveLocationId(), item.getBusinessScopeCode(), item.getScopeKey(),
                    item.getTargetPercentage(), item.getMinimumPercentage(),
                    item.getMaximumPercentage(), item.getTargetQuantity(), item.getTargetAmount(),
                    item.getPriority(), item.getItemStatus(), item.getCreatedAt());
        }
    }

    public record PolicyDetailVO(PolicyVO policy, PolicyVersionVO version,
            List<AllocationItemVO> currentItems)
    {
    }

    public record PolicyVersionDetailVO(PolicyVersionVO version, List<AllocationItemVO> items)
    {
    }
}
