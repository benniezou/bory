package com.bory.scm.supplier.supply.vo;

import java.time.LocalDateTime;
import java.util.List;

import com.bory.scm.supplier.supply.domain.ScmSupplierMaterial;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualification;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationApply;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReceive;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationReview;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyQualificationVersion;
import com.bory.scm.supplier.supply.domain.ScmSupplierSupplyShipping;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots;
import com.bory.scm.supplier.supply.support.ScmSupplierSupplySnapshots.SupplySnapshot;
import com.fasterxml.jackson.annotation.JsonFormat;

/**
 * SCM G08 供应商物料及供货资格响应对象。
 */
public final class ScmSupplierSupplyVOs
{
    private ScmSupplierSupplyVOs()
    {
    }

    public record MaterialVO(
            Long id,
            String supplierMaterialCode,
            Long supplierId,
            Long materialId,
            String cooperationType,
            String cooperationStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime firstCooperationAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime lastCooperationAt,
            String remark,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static MaterialVO from(ScmSupplierMaterial material)
        {
            return new MaterialVO(material.getId(), material.getSupplierMaterialCode(), material.getSupplierId(),
                    material.getMaterialId(), material.getCooperationType(), material.getCooperationStatus(),
                    material.getFirstCooperationAt(), material.getLastCooperationAt(), material.getRemark(),
                    material.getCreatedAt(), material.getUpdatedAt());
        }
    }

    public record QualificationVO(
            Long id,
            String qualificationCode,
            Long supplierId,
            Long supplierMaterialId,
            Long materialId,
            Long sourceId,
            Long sourceRelId,
            Integer sourceRelVersionNo,
            Long sourceSiteId,
            String receiveScopeType,
            String qualificationStatus,
            Long currentVersionId,
            Integer version,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime approvedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static QualificationVO from(ScmSupplierSupplyQualification qualification)
        {
            return new QualificationVO(qualification.getId(), qualification.getQualificationCode(),
                    qualification.getSupplierId(), qualification.getSupplierMaterialId(),
                    qualification.getMaterialId(), qualification.getSourceId(), qualification.getSourceRelId(),
                    qualification.getSourceRelVersionNo(), qualification.getSourceSiteId(),
                    qualification.getReceiveScopeType(), qualification.getQualificationStatus(),
                    qualification.getCurrentVersionId(), qualification.getVersion(), qualification.getApprovedAt(),
                    qualification.getExpireAt(), qualification.getCreatedAt(), qualification.getUpdatedAt());
        }
    }

    public record ShippingSiteVO(Long supplierSiteId, Integer isPrimary)
    {
    }

    public record VersionVO(
            Long id,
            Long supplyQualificationId,
            Integer versionNo,
            Long supplierId,
            Long materialId,
            Long sourceId,
            Long sourceRelId,
            Integer sourceRelVersionNo,
            Long sourceSiteId,
            String receiveScopeType,
            Integer snapshotSchemaVersion,
            String snapshotDigest,
            String reviewStatus,
            String versionStatus,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            List<Long> receiveLocationIds,
            List<ShippingSiteVO> shippingSites)
    {
        public static VersionVO from(ScmSupplierSupplyQualificationVersion version)
        {
            SupplySnapshot snapshot = ScmSupplierSupplySnapshots.parse(version.getQualificationSnapshot());
            List<Long> locationIds = snapshot.receiveLocationIds() == null ? List.of()
                    : snapshot.receiveLocationIds();
            List<ShippingSiteVO> shippingSites = snapshot.shippingSites() == null ? List.of()
                    : snapshot.shippingSites().stream()
                            .map(site -> new ShippingSiteVO(site.supplierSiteId(), site.isPrimary()))
                            .toList();
            return new VersionVO(version.getId(), version.getSupplyQualificationId(), version.getVersionNo(),
                    version.getSupplierId(), version.getMaterialId(), version.getSourceId(),
                    version.getSourceRelId(), version.getSourceRelVersionNo(), version.getSourceSiteId(),
                    version.getReceiveScopeType(), version.getSnapshotSchemaVersion(),
                    version.getSnapshotDigest(), version.getReviewStatus(), version.getVersionStatus(),
                    version.getEffectiveAt(), version.getExpireAt(), version.getCreatedAt(), locationIds,
                    shippingSites);
        }
    }

    public record ReceiveVO(
            Long id,
            Long supplyQualificationId,
            Long receiveLocationId,
            Integer isCurrent,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReceiveVO from(ScmSupplierSupplyQualificationReceive receive)
        {
            return new ReceiveVO(receive.getId(), receive.getSupplyQualificationId(),
                    receive.getReceiveLocationId(), receive.getIsCurrent(), receive.getEffectiveAt(),
                    receive.getExpireAt(), receive.getCreatedAt());
        }
    }

    public record ShippingVO(
            Long id,
            Long supplyQualificationId,
            Long supplierSiteId,
            String shippingStatus,
            Integer isPrimary,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ShippingVO from(ScmSupplierSupplyShipping shipping)
        {
            return new ShippingVO(shipping.getId(), shipping.getSupplyQualificationId(),
                    shipping.getSupplierSiteId(), shipping.getShippingStatus(), shipping.getIsPrimary(),
                    shipping.getEffectiveAt(), shipping.getExpireAt(), shipping.getCreatedAt());
        }
    }

    public record ApplyVO(
            Long id,
            String applyCode,
            Long supplyQualificationId,
            Long supplierId,
            Long supplierMaterialId,
            Long materialId,
            Long sourceId,
            Long sourceRelId,
            Long sourceSiteId,
            String applyType,
            Long proposedVersionId,
            String applyStatus,
            Long applicantId,
            String applyReason,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime submittedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ApplyVO from(ScmSupplierSupplyQualificationApply apply)
        {
            return new ApplyVO(apply.getId(), apply.getApplyCode(), apply.getSupplyQualificationId(),
                    apply.getSupplierId(), apply.getSupplierMaterialId(), apply.getMaterialId(),
                    apply.getSourceId(), apply.getSourceRelId(), apply.getSourceSiteId(),
                    apply.getApplyType(), apply.getProposedVersionId(), apply.getApplyStatus(),
                    apply.getApplicantId(), apply.getApplyReason(), apply.getSubmittedAt(),
                    apply.getCreatedAt());
        }
    }

    public record ReviewVO(
            Long id,
            Long applyId,
            Long qualificationVersionId,
            Integer reviewRound,
            Long reviewerId,
            String reviewResult,
            String reviewComment,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime reviewedAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ReviewVO from(ScmSupplierSupplyQualificationReview review)
        {
            return new ReviewVO(review.getId(), review.getApplyId(), review.getQualificationVersionId(),
                    review.getReviewRound(), review.getReviewerId(), review.getReviewResult(),
                    review.getReviewComment(), review.getReviewedAt(), review.getCreatedAt());
        }
    }

    public record QualificationDetailVO(
            QualificationVO qualification,
            VersionVO currentVersion,
            List<ReceiveVO> receives,
            List<ShippingVO> shippings)
    {
    }

    public record ApplyDetailVO(
            ApplyVO apply,
            VersionVO proposedVersion,
            List<ReviewVO> reviews)
    {
    }
}
