package com.bory.scm.supplier.admission.support;

import java.util.List;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.support.ScmSnapshotSupport;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * G04 准入申请资料与冻结规则快照的序列化/脱敏工具。
 */
public final class ScmSupplierAdmissionSnapshots
{
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private ScmSupplierAdmissionSnapshots()
    {
    }

    public record ProposedCategorySnapshot(
            Long categoryId,
            String categoryDimension,
            String categoryCode,
            String categoryName,
            Integer isPrimary)
    {
    }

    public record ProposedSupplierDataSnapshot(
            Integer schemaVersion,
            String proposedSupplierName,
            String supplierNameEn,
            String supplierShortName,
            String registrationCountryCode,
            String registrationType,
            String registrationNoEncrypted,
            String registrationNoHash,
            String legalRepresentative,
            String registeredAddress,
            String businessAddress,
            String establishmentDate,
            String registeredCapital,
            String registeredCapitalCurrency,
            String businessScope,
            List<ProposedCategorySnapshot> categories,
            List<String> businessScopeCodes,
            List<Long> materialCategoryIds)
    {
    }

    public record SanitizedProposedSupplierDataSnapshot(
            Integer schemaVersion,
            String proposedSupplierName,
            String supplierNameEn,
            String supplierShortName,
            String registrationCountryCode,
            String registrationType,
            Boolean hasRegistrationNo,
            String legalRepresentative,
            String registeredAddress,
            String businessAddress,
            String establishmentDate,
            String registeredCapital,
            String registeredCapitalCurrency,
            String businessScope,
            List<ProposedCategorySnapshot> categories,
            List<String> businessScopeCodes,
            List<Long> materialCategoryIds)
    {
    }

    public record RuleScopeSnapshot(
            Long id,
            String categoryDimension,
            Long categoryId,
            String businessScopeCode,
            Long materialCategoryId,
            Integer isExclude)
    {
    }

    public record RuleStepSnapshot(
            Long id,
            Integer stepNo,
            Long departmentId,
            String permissionCode,
            Integer requiredFlag)
    {
    }

    public record FrozenRuleSnapshot(
            Integer schemaVersion,
            Long ruleId,
            String ruleCode,
            String ruleName,
            Integer versionNo,
            Integer maxReviewLevel,
            String effectiveAt,
            String expireAt,
            List<RuleScopeSnapshot> scopes,
            List<RuleStepSnapshot> steps,
            String frozenAt)
    {
    }

    public static String serializeProposed(ProposedSupplierDataSnapshot snapshot)
    {
        return ScmSnapshotSupport.build(snapshot).json();
    }

    public static ProposedSupplierDataSnapshot parseProposed(String json)
    {
        if (json == null || json.isBlank())
        {
            throw new ServiceException("准入申请资料快照不能为空");
        }
        try
        {
            return MAPPER.readValue(json, ProposedSupplierDataSnapshot.class);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("准入申请资料快照格式不正确");
        }
    }

    public static String sanitizeProposed(String json)
    {
        if (json == null || json.isBlank())
        {
            return null;
        }
        ProposedSupplierDataSnapshot snapshot = parseProposed(json);
        boolean hasRegistrationNo = snapshot.registrationNoHash() != null
                || snapshot.registrationNoEncrypted() != null;
        SanitizedProposedSupplierDataSnapshot sanitized = new SanitizedProposedSupplierDataSnapshot(
                snapshot.schemaVersion(), snapshot.proposedSupplierName(), snapshot.supplierNameEn(),
                snapshot.supplierShortName(), snapshot.registrationCountryCode(),
                snapshot.registrationType(), hasRegistrationNo, snapshot.legalRepresentative(),
                snapshot.registeredAddress(), snapshot.businessAddress(), snapshot.establishmentDate(),
                snapshot.registeredCapital(), snapshot.registeredCapitalCurrency(), snapshot.businessScope(),
                snapshot.categories(), snapshot.businessScopeCodes(), snapshot.materialCategoryIds());
        return ScmSnapshotSupport.build(sanitized).json();
    }

    public static boolean hasRegistrationNo(String json)
    {
        ProposedSupplierDataSnapshot snapshot = parseProposed(json);
        return snapshot.registrationNoHash() != null || snapshot.registrationNoEncrypted() != null;
    }

    public static String serializeFrozenRule(FrozenRuleSnapshot snapshot)
    {
        return ScmSnapshotSupport.build(snapshot).json();
    }

    public static FrozenRuleSnapshot parseFrozenRule(String json)
    {
        if (json == null || json.isBlank())
        {
            throw new ServiceException("准入申请未冻结有效准入规则快照");
        }
        try
        {
            return MAPPER.readValue(json, FrozenRuleSnapshot.class);
        }
        catch (JacksonException e)
        {
            throw new ServiceException("准入规则快照格式不正确");
        }
    }
}
