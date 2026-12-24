package com.bory.scm.supplier.portal.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalIdentity;
import com.bory.scm.supplier.portal.domain.ScmSupplierPortalRequestLog;

public final class ScmSupplierPortalVOs
{
    private ScmSupplierPortalVOs()
    {
    }

    public record IdentityVO(Long id, String portalSystem, String externalUserId,
            String externalUsername, Long supplierId, Long supplierContactId,
            String identityStatus, Long permissionVersion,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastLoginAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastAccessAt,
            Long boundBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime boundAt,
            Long disabledBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime disabledAt,
            String disabledReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static IdentityVO from(ScmSupplierPortalIdentity identity)
        {
            return new IdentityVO(identity.getId(), identity.getPortalSystem(),
                    identity.getExternalUserId(), identity.getExternalUsername(),
                    identity.getSupplierId(), identity.getSupplierContactId(),
                    identity.getIdentityStatus(), identity.getPermissionVersion(),
                    identity.getEffectiveAt(), identity.getExpireAt(), identity.getLastLoginAt(),
                    identity.getLastAccessAt(), identity.getBoundBy(), identity.getBoundAt(),
                    identity.getDisabledBy(), identity.getDisabledAt(),
                    identity.getDisabledReason(), identity.getCreatedAt(),
                    identity.getUpdatedAt());
        }
    }

    public record PortalAccessContextVO(Long identityId, String portalSystem,
            String externalUserId, Long supplierId, Long supplierContactId,
            Long permissionVersion, String identityStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime accessTime)
    {
    }

    public record PortalRequestContextVO(Long id, String portalSystem, String requestId,
            String idempotencyKey, String externalUserId, Long supplierId, String apiCode,
            String businessType, String businessId, String requestStatus, String responseDigest,
            String errorCode,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
            Long durationMs, boolean replay)
    {
        public static PortalRequestContextVO from(ScmSupplierPortalRequestLog log, boolean replay)
        {
            return new PortalRequestContextVO(log.getId(), log.getPortalSystem(),
                    log.getRequestId(), log.getIdempotencyKey(), log.getExternalUserId(),
                    log.getSupplierId(), log.getApiCode(), log.getBusinessType(),
                    log.getBusinessId(), log.getRequestStatus(), log.getResponseDigest(),
                    log.getErrorCode(), log.getStartedAt(), log.getCompletedAt(),
                    log.getDurationMs(), replay);
        }
    }

    public record RequestLogVO(Long id, String portalSystem, String requestId,
            String idempotencyKey, String externalUserId, Long supplierId, String apiCode,
            String businessType, String businessId, String requestDigest,
            String responseDigest, String requestStatus, String errorCode,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime completedAt,
            Long durationMs,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RequestLogVO from(ScmSupplierPortalRequestLog log)
        {
            return new RequestLogVO(log.getId(), log.getPortalSystem(), log.getRequestId(),
                    log.getIdempotencyKey(), log.getExternalUserId(), log.getSupplierId(),
                    log.getApiCode(), log.getBusinessType(), log.getBusinessId(),
                    log.getRequestDigest(), log.getResponseDigest(), log.getRequestStatus(),
                    log.getErrorCode(), log.getStartedAt(), log.getCompletedAt(),
                    log.getDurationMs(), log.getCreatedAt());
        }
    }
}
