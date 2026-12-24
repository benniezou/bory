package com.bory.scm.supplier.master.vo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.bory.scm.supplier.master.domain.ScmSupplier;
import com.bory.scm.supplier.master.domain.ScmSupplierCategory;
import com.bory.scm.supplier.master.domain.ScmSupplierContact;
import com.bory.scm.supplier.master.domain.ScmSupplierContactType;
import com.bory.scm.supplier.support.SupplierMaskUtils;

/**
 * SCM G01 供应商基础域响应对象。
 */
public final class ScmSupplierVOs
{
    private ScmSupplierVOs()
    {
    }

    public record SupplierVO(
            Long id,
            String supplierCode,
            String supplierName,
            String supplierNameEn,
            String supplierShortName,
            String registrationCountryCode,
            String registrationType,
            Boolean hasRegistrationNo,
            String legalRepresentative,
            String registeredAddress,
            String businessAddress,
            @JsonFormat(pattern = "yyyy-MM-dd") LocalDate establishmentDate,
            BigDecimal registeredCapital,
            String registeredCapitalCurrency,
            String businessScope,
            String admissionStatus,
            String cooperationStatus,
            String riskLevel,
            String managementLevelCode,
            Long managementLevelChangeId,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime managementLevelUpdatedAt,
            Long currentProfileVersionId,
            Integer profileVersion,
            String supplierStatus,
            String remark,
            Long createdBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            Long updatedBy,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static SupplierVO from(ScmSupplier e)
        {
            if (e == null)
            {
                return null;
            }
            return new SupplierVO(e.getId(), e.getSupplierCode(), e.getSupplierName(), e.getSupplierNameEn(),
                    e.getSupplierShortName(), e.getRegistrationCountryCode(), e.getRegistrationType(),
                    e.getRegistrationNoHash() != null, e.getLegalRepresentative(), e.getRegisteredAddress(),
                    e.getBusinessAddress(), e.getEstablishmentDate(), e.getRegisteredCapital(),
                    e.getRegisteredCapitalCurrency(), e.getBusinessScope(), e.getAdmissionStatus(),
                    e.getCooperationStatus(), e.getRiskLevel(), e.getManagementLevelCode(),
                    e.getManagementLevelChangeId(), e.getManagementLevelUpdatedAt(), e.getCurrentProfileVersionId(),
                    e.getProfileVersion(), e.getSupplierStatus(), e.getRemark(), e.getCreatedBy(), e.getCreatedAt(),
                    e.getUpdatedBy(), e.getUpdatedAt());
        }
    }

    public record CategoryVO(
            Long id,
            String categoryCode,
            String categoryName,
            String categoryDimension,
            Long parentId,
            String description,
            Integer sortOrder,
            String status,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt)
    {
        public static CategoryVO from(ScmSupplierCategory e)
        {
            if (e == null)
            {
                return null;
            }
            return new CategoryVO(e.getId(), e.getCategoryCode(), e.getCategoryName(), e.getCategoryDimension(),
                    e.getParentId(), e.getDescription(), e.getSortOrder(), e.getStatus(), e.getCreatedAt(),
                    e.getUpdatedAt());
        }
    }

    public record CategoryRelVO(
            Long id,
            Long categoryId,
            String categoryCode,
            String categoryName,
            String categoryDimension,
            Integer isPrimary,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt)
    {
    }

    public record DetailVO(SupplierVO supplier, List<CategoryRelVO> categories)
    {
    }

    public record ContactRoleVO(
            Long id,
            Long contactTypeId,
            String contactTypeCode,
            String contactTypeName,
            Integer isPrimary,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt)
    {
    }

    public record ContactVO(
            Long id,
            Long supplierId,
            String contactCode,
            String contactName,
            String contactNameEn,
            String genderCode,
            String mobile,
            String telephone,
            String email,
            String positionName,
            String departmentName,
            String preferredLanguage,
            Integer isActive,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime effectiveAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime expireAt,
            String remark,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime updatedAt,
            List<ContactRoleVO> roles)
    {
        public static ContactVO from(ScmSupplierContact e, List<ContactRoleVO> roles, boolean unmask)
        {
            if (e == null)
            {
                return null;
            }
            String mobile = unmask ? e.getMobile() : SupplierMaskUtils.maskMobile(e.getMobile());
            String email = unmask ? e.getEmail() : SupplierMaskUtils.maskEmail(e.getEmail());
            return new ContactVO(e.getId(), e.getSupplierId(), e.getContactCode(), e.getContactName(),
                    e.getContactNameEn(), e.getGenderCode(), mobile, e.getTelephone(), email, e.getPositionName(),
                    e.getDepartmentName(), e.getPreferredLanguage(), e.getIsActive(), e.getEffectiveAt(),
                    e.getExpireAt(), e.getRemark(), e.getCreatedAt(), e.getUpdatedAt(),
                    roles == null ? List.of() : List.copyOf(roles));
        }
    }

    public record ContactTypeVO(
            Long id,
            String typeCode,
            String typeName,
            String description,
            Integer sortOrder,
            String status,
            @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime createdAt)
    {
        public static ContactTypeVO from(ScmSupplierContactType e)
        {
            if (e == null)
            {
                return null;
            }
            return new ContactTypeVO(e.getId(), e.getTypeCode(), e.getTypeName(), e.getDescription(),
                    e.getSortOrder(), e.getStatus(), e.getCreatedAt());
        }
    }
}
