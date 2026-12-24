package com.bory.scm.supplier.strategy.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategy;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyScope;
import com.bory.scm.supplier.strategy.domain.ScmSupplierPurchaseStrategyVersion;

public final class ScmSupplierStrategyVOs
{
    private ScmSupplierStrategyVOs()
    {
    }

    public record StrategyVO(Long id, String strategyCode, String strategyName, Long supplierId,
            String strategyType, String strategyStatus, Long currentVersionId, Integer priority,
            String description, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static StrategyVO from(ScmSupplierPurchaseStrategy strategy)
        {
            return new StrategyVO(strategy.getId(), strategy.getStrategyCode(), strategy.getStrategyName(),
                    strategy.getSupplierId(), strategy.getStrategyType(), strategy.getStrategyStatus(),
                    strategy.getCurrentVersionId(), strategy.getPriority(), strategy.getDescription(),
                    strategy.getCreatedBy(), strategy.getCreatedAt(), strategy.getUpdatedAt());
        }
    }

    public record ScopeVO(Long id, Long strategyId, Long strategyVersionId, String targetType,
            Long targetId, Long materialId, Long materialCategoryId, Long sourceId, Long sourceSiteId,
            Long receiveLocationId, String businessScopeCode, String scopeMode, Integer priority,
            String scopeKey, @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ScopeVO from(ScmSupplierPurchaseStrategyScope scope)
        {
            return new ScopeVO(scope.getId(), scope.getStrategyId(), scope.getStrategyVersionId(),
                    scope.getTargetType(), scope.getTargetId(), scope.getMaterialId(),
                    scope.getMaterialCategoryId(), scope.getSourceId(), scope.getSourceSiteId(),
                    scope.getReceiveLocationId(), scope.getBusinessScopeCode(), scope.getScopeMode(),
                    scope.getPriority(), scope.getScopeKey(), scope.getCreatedAt());
        }
    }

    public record StrategyVersionVO(Long id, Long strategyId, Integer versionNo, String strategyType,
            Integer priority, String strategySnapshot, String snapshotSchemaVersion,
            String snapshotDigest, String versionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt, Long approvedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt, Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static StrategyVersionVO from(ScmSupplierPurchaseStrategyVersion version)
        {
            return new StrategyVersionVO(version.getId(), version.getStrategyId(), version.getVersionNo(),
                    version.getStrategyType(), version.getPriority(), version.getStrategySnapshot(),
                    version.getSnapshotSchemaVersion(), version.getSnapshotDigest(),
                    version.getVersionStatus(), version.getEffectiveAt(), version.getExpireAt(),
                    version.getApprovedBy(), version.getApprovedAt(), version.getCreatedBy(),
                    version.getCreatedAt());
        }
    }

    public record StrategyDetailVO(StrategyVO strategy, StrategyVersionVO version, List<ScopeVO> scopes)
    {
    }

    public record StrategyVersionDetailVO(StrategyVersionVO version, List<ScopeVO> scopes)
    {
    }

    public record ResolvedStrategyVO(boolean matched, Long strategyId, Long versionId,
            String strategyCode, String strategyName, String strategyType, Integer priority,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            String matchedScopeType, String resolutionNote)
    {
    }
}
