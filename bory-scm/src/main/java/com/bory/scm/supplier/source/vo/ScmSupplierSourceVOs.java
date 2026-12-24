package com.bory.scm.supplier.source.vo;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.source.domain.ScmSupplierSource;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceRelation;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSite;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceSiteVersion;
import com.bory.scm.supplier.source.domain.ScmSupplierSourceVersion;

/**
 * SCM G03 生产来源域响应对象。
 */
public final class ScmSupplierSourceVOs
{
    private ScmSupplierSourceVOs()
    {
    }

    public record SourceVO(
            Long id,
            String sourceCode,
            String sourceName,
            String sourceType,
            String registrationCountryCode,
            Boolean hasRegistrationNo,
            String legalRepresentative,
            String registeredAddress,
            String verificationStatus,
            String cooperationStatus,
            Long currentVersionId,
            Integer version,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static SourceVO from(ScmSupplierSource e)
        {
            if (e == null)
            {
                return null;
            }
            return new SourceVO(e.getId(), e.getSourceCode(), e.getSourceName(), e.getSourceType(),
                    e.getRegistrationCountryCode(), e.getRegistrationNoHash() != null,
                    e.getLegalRepresentative(), e.getRegisteredAddress(), e.getVerificationStatus(),
                    e.getCooperationStatus(), e.getCurrentVersionId(), e.getVersion(),
                    e.getCreatedAt(), e.getUpdatedAt());
        }
    }

    public record SourceVersionVO(
            Long id,
            Long sourceId,
            Integer versionNo,
            String changeReason,
            String sourceSnapshot,
            Integer snapshotSchemaVersion,
            String snapshotDigest,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static SourceVersionVO from(ScmSupplierSourceVersion e)
        {
            if (e == null)
            {
                return null;
            }
            return new SourceVersionVO(e.getId(), e.getSourceId(), e.getVersionNo(), e.getChangeReason(),
                    e.getSourceSnapshot(), e.getSnapshotSchemaVersion(), e.getSnapshotDigest(),
                    e.getEffectiveAt(), e.getCreatedAt());
        }
    }

    public record RelationVO(
            Long id,
            Long supplierId,
            Long sourceId,
            String relationshipType,
            String authorizationNo,
            Long authorizationFileId,
            String verificationStatus,
            String relationshipStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            Integer isCurrent,
            Integer versionNo,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static RelationVO from(ScmSupplierSourceRelation e)
        {
            if (e == null)
            {
                return null;
            }
            return new RelationVO(e.getId(), e.getSupplierId(), e.getSourceId(), e.getRelationshipType(),
                    e.getAuthorizationNo(), e.getAuthorizationFileId(), e.getVerificationStatus(),
                    e.getRelationshipStatus(), e.getEffectiveAt(), e.getExpireAt(), e.getIsCurrent(),
                    e.getVersionNo(), e.getCreatedAt());
        }
    }

    public record SiteVO(
            Long id,
            Long sourceId,
            String sourceSiteCode,
            String sourceSiteName,
            String countryCode,
            String province,
            String city,
            String address,
            String productionScope,
            String verificationStatus,
            String siteStatus,
            Long currentVersionId,
            Integer version,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static SiteVO from(ScmSupplierSourceSite e)
        {
            if (e == null)
            {
                return null;
            }
            return new SiteVO(e.getId(), e.getSourceId(), e.getSourceSiteCode(), e.getSourceSiteName(),
                    e.getCountryCode(), e.getProvince(), e.getCity(), e.getAddress(), e.getProductionScope(),
                    e.getVerificationStatus(), e.getSiteStatus(), e.getCurrentVersionId(), e.getVersion(),
                    e.getCreatedAt());
        }
    }

    public record SiteVersionVO(
            Long id,
            Long sourceSiteId,
            Integer versionNo,
            String changeReason,
            String siteSnapshot,
            Integer snapshotSchemaVersion,
            String snapshotDigest,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static SiteVersionVO from(ScmSupplierSourceSiteVersion e)
        {
            if (e == null)
            {
                return null;
            }
            return new SiteVersionVO(e.getId(), e.getSourceSiteId(), e.getVersionNo(), e.getChangeReason(),
                    e.getSiteSnapshot(), e.getSnapshotSchemaVersion(), e.getSnapshotDigest(),
                    e.getEffectiveAt(), e.getCreatedAt());
        }
    }
}
