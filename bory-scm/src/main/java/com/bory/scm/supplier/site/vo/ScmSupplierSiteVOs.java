package com.bory.scm.supplier.site.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.site.domain.ScmSupplierSite;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteUsage;
import com.bory.scm.supplier.site.domain.ScmSupplierSiteVersion;

/**
 * SCM G02 供应商地点响应对象。
 */
public final class ScmSupplierSiteVOs
{
    private ScmSupplierSiteVOs()
    {
    }

    public record SiteUsageVO(
            Long id,
            Long supplierSiteId,
            String usageCode,
            Integer isPrimary,
            Integer isCurrent,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static SiteUsageVO from(ScmSupplierSiteUsage e)
        {
            if (e == null)
            {
                return null;
            }
            return new SiteUsageVO(e.getId(), e.getSupplierSiteId(), e.getUsageCode(), e.getIsPrimary(),
                    e.getIsCurrent(), e.getEffectiveAt(), e.getExpireAt(), e.getCreatedAt());
        }
    }

    public record SiteVO(
            Long id,
            Long supplierId,
            String siteCode,
            String siteName,
            String countryCode,
            String province,
            String city,
            String district,
            String address,
            BigDecimal longitude,
            BigDecimal latitude,
            String contactName,
            String contactPhone,
            String status,
            Long currentVersionId,
            Integer version,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt,
            List<SiteUsageVO> usages)
    {
        public static SiteVO from(ScmSupplierSite e, List<SiteUsageVO> usages)
        {
            if (e == null)
            {
                return null;
            }
            return new SiteVO(e.getId(), e.getSupplierId(), e.getSiteCode(), e.getSiteName(),
                    e.getCountryCode(), e.getProvince(), e.getCity(), e.getDistrict(), e.getAddress(),
                    e.getLongitude(), e.getLatitude(), e.getContactName(), e.getContactPhone(),
                    e.getStatus(), e.getCurrentVersionId(), e.getVersion(), e.getCreatedAt(), e.getUpdatedAt(),
                    usages == null ? List.of() : List.copyOf(usages));
        }
    }

    public record SiteVersionVO(
            Long id,
            Long supplierSiteId,
            Integer versionNo,
            String changeReason,
            String siteSnapshot,
            Integer snapshotSchemaVersion,
            String snapshotDigest,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static SiteVersionVO from(ScmSupplierSiteVersion e)
        {
            if (e == null)
            {
                return null;
            }
            return new SiteVersionVO(e.getId(), e.getSupplierSiteId(), e.getVersionNo(), e.getChangeReason(),
                    e.getSiteSnapshot(), e.getSnapshotSchemaVersion(), e.getSnapshotDigest(),
                    e.getEffectiveAt(), e.getCreatedAt());
        }
    }
}
