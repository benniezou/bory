package com.bory.scm.supplier.portal.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class ScmSupplierPortalDtos
{
    private ScmSupplierPortalDtos()
    {
    }

    public static class IdentityQuery
    {
        private String portalSystem;
        private Long supplierId;
        private String identityStatus;
        private String keyword;

        public String getPortalSystem() { return portalSystem; }
        public void setPortalSystem(String portalSystem) { this.portalSystem = portalSystem; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getIdentityStatus() { return identityStatus; }
        public void setIdentityStatus(String identityStatus) { this.identityStatus = identityStatus; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
    }

    public static class RequestLogQuery
    {
        private String portalSystem;
        private Long supplierId;
        private String externalUserId;
        private String requestStatus;
        private String keyword;

        public String getPortalSystem() { return portalSystem; }
        public void setPortalSystem(String portalSystem) { this.portalSystem = portalSystem; }
        public Long getSupplierId() { return supplierId; }
        public void setSupplierId(Long supplierId) { this.supplierId = supplierId; }
        public String getExternalUserId() { return externalUserId; }
        public void setExternalUserId(String externalUserId) { this.externalUserId = externalUserId; }
        public String getRequestStatus() { return requestStatus; }
        public void setRequestStatus(String requestStatus) { this.requestStatus = requestStatus; }
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }
    }

    public record IdentityBindRequest(
            @NotBlank String portalSystem,
            @NotBlank String externalUserId,
            String externalUsername,
            @NotNull Long supplierId,
            Long supplierContactId,
            @NotNull Long operatorId,
            LocalDateTime effectiveAt,
            LocalDateTime expireAt)
    {
    }

    public record IdentityStatusChangeRequest(
            @NotBlank String identityStatus,
            String reason)
    {
    }

    public record PortalAccessRequest(
            @NotBlank String portalSystem,
            @NotBlank String externalUserId,
            Long claimedSupplierId,
            LocalDateTime accessTime)
    {
    }

    public record PortalRequestBeginRequest(
            @NotBlank String portalSystem,
            @NotBlank String requestId,
            String idempotencyKey,
            @NotBlank String externalUserId,
            Long claimedSupplierId,
            @NotBlank String apiCode,
            String businessType,
            String businessId,
            @NotBlank String requestDigest,
            LocalDateTime startedAt)
    {
        public PortalRequestBeginRequest(String portalSystem, String requestId, String idempotencyKey,
                String externalUserId, Long claimedSupplierId, String apiCode, String businessType,
                String requestDigest, LocalDateTime startedAt)
        {
            this(portalSystem, requestId, idempotencyKey, externalUserId, claimedSupplierId,
                    apiCode, businessType, null, requestDigest, startedAt);
        }
    }

    public record PortalRequestCompleteRequest(
            @NotNull Long logId,
            @NotBlank String requestStatus,
            String responseDigest,
            String errorCode,
            LocalDateTime completedAt)
    {
    }
}
