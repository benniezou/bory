package com.bory.scm.supplier.qualification.constants;

import java.util.Set;

/**
 * SCM G07 供应商资质域常量与状态机规则。
 */
public final class ScmSupplierQualificationConstants
{
    private ScmSupplierQualificationConstants()
    {
    }

    public static final String OWNER_TYPE_SUPPLIER = "SUPPLIER";
    public static final String OWNER_TYPE_SOURCE = "SOURCE";
    public static final String OWNER_TYPE_SOURCE_SITE = "SOURCE_SITE";
    public static final Set<String> OWNER_TYPES = Set.of(
            OWNER_TYPE_SUPPLIER, OWNER_TYPE_SOURCE, OWNER_TYPE_SOURCE_SITE);

    public static final Set<String> QUALIFICATION_CATEGORIES = Set.of(
            "BUSINESS_LICENSE", "TAX", "QUALITY_SYSTEM", "ENVIRONMENT", "SAFETY",
            "PRODUCTION", "INDUSTRY", "AUTHORIZATION", "OTHER");

    public static final String EXPIRY_ACTION_WARNING_ONLY = "WARNING_ONLY";
    public static final String EXPIRY_ACTION_BLOCK_NEW_QUALIFICATION = "BLOCK_NEW_QUALIFICATION";
    public static final String EXPIRY_ACTION_SUSPEND_RELATED_SUPPLY = "SUSPEND_RELATED_SUPPLY";
    public static final String EXPIRY_ACTION_REQUIRE_REVIEW = "REQUIRE_REVIEW";
    public static final Set<String> EXPIRY_ACTIONS = Set.of(
            EXPIRY_ACTION_WARNING_ONLY, EXPIRY_ACTION_BLOCK_NEW_QUALIFICATION,
            EXPIRY_ACTION_SUSPEND_RELATED_SUPPLY, EXPIRY_ACTION_REQUIRE_REVIEW);

    public static final String TYPE_STATUS_ACTIVE = "ACTIVE";
    public static final String TYPE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> TYPE_STATUSES = Set.of(TYPE_STATUS_ACTIVE, TYPE_STATUS_INACTIVE);

    public static final String RULE_STATUS_DRAFT = "DRAFT";
    public static final String RULE_STATUS_ACTIVE = "ACTIVE";
    public static final String RULE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> RULE_STATUSES = Set.of(
            RULE_STATUS_DRAFT, RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE);

    public static final String QUALIFICATION_STATUS_PENDING = "PENDING";
    public static final String QUALIFICATION_STATUS_ACTIVE = "ACTIVE";
    public static final String QUALIFICATION_STATUS_EXPIRED = "EXPIRED";
    public static final String QUALIFICATION_STATUS_SUSPENDED = "SUSPENDED";
    public static final String QUALIFICATION_STATUS_REVOKED = "REVOKED";
    public static final String QUALIFICATION_STATUS_CLOSED = "CLOSED";
    public static final Set<String> QUALIFICATION_STATUSES = Set.of(
            QUALIFICATION_STATUS_PENDING, QUALIFICATION_STATUS_ACTIVE, QUALIFICATION_STATUS_EXPIRED,
            QUALIFICATION_STATUS_SUSPENDED, QUALIFICATION_STATUS_REVOKED, QUALIFICATION_STATUS_CLOSED);
    public static final Set<String> NON_VERSIONABLE_STATUSES = Set.of(
            QUALIFICATION_STATUS_CLOSED, QUALIFICATION_STATUS_REVOKED);

    public static final String SCOPE_TYPE_ALL = "ALL";
    public static final String SCOPE_TYPE_MATERIAL = "MATERIAL";
    public static final String SCOPE_TYPE_MATERIAL_CATEGORY = "MATERIAL_CATEGORY";
    public static final String SCOPE_TYPE_SOURCE_SITE = "SOURCE_SITE";
    public static final String SCOPE_TYPE_SUPPLY_SCOPE = "SUPPLY_SCOPE";
    public static final Set<String> SCOPE_TYPES = Set.of(
            SCOPE_TYPE_ALL, SCOPE_TYPE_MATERIAL, SCOPE_TYPE_MATERIAL_CATEGORY,
            SCOPE_TYPE_SOURCE_SITE, SCOPE_TYPE_SUPPLY_SCOPE);

    public static final String SCOPE_STATUS_ACTIVE = "ACTIVE";
    public static final String SCOPE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> SCOPE_STATUSES = Set.of(SCOPE_STATUS_ACTIVE, SCOPE_STATUS_INACTIVE);

    public static final String REVIEW_STATUS_DRAFT = "DRAFT";
    public static final String REVIEW_STATUS_SUBMITTED = "SUBMITTED";
    public static final String REVIEW_STATUS_UNDER_REVIEW = "UNDER_REVIEW";
    public static final String REVIEW_STATUS_APPROVED = "APPROVED";
    public static final String REVIEW_STATUS_REJECTED = "REJECTED";
    public static final String REVIEW_STATUS_RETURNED = "RETURNED";
    public static final Set<String> REVIEW_STATUSES = Set.of(
            REVIEW_STATUS_DRAFT, REVIEW_STATUS_SUBMITTED, REVIEW_STATUS_UNDER_REVIEW,
            REVIEW_STATUS_APPROVED, REVIEW_STATUS_REJECTED, REVIEW_STATUS_RETURNED);
    public static final Set<String> EDITABLE_REVIEW_STATUSES = Set.of(
            REVIEW_STATUS_DRAFT, REVIEW_STATUS_RETURNED);
    public static final Set<String> REVIEWABLE_REVIEW_STATUSES = Set.of(
            REVIEW_STATUS_SUBMITTED, REVIEW_STATUS_UNDER_REVIEW);

    public static final String VERSION_STATUS_PENDING = "PENDING";
    public static final String VERSION_STATUS_ACTIVE = "ACTIVE";
    public static final String VERSION_STATUS_SUPERSEDED = "SUPERSEDED";
    public static final String VERSION_STATUS_EXPIRED = "EXPIRED";
    public static final String VERSION_STATUS_REVOKED = "REVOKED";
    public static final Set<String> VERSION_STATUSES = Set.of(
            VERSION_STATUS_PENDING, VERSION_STATUS_ACTIVE, VERSION_STATUS_SUPERSEDED,
            VERSION_STATUS_EXPIRED, VERSION_STATUS_REVOKED);

    public static final String REVIEW_RESULT_APPROVED = "APPROVED";
    public static final String REVIEW_RESULT_REJECTED = "REJECTED";
    public static final String REVIEW_RESULT_RETURNED = "RETURNED";
    public static final Set<String> REVIEW_RESULTS = Set.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED, REVIEW_RESULT_RETURNED);

    public static final int SNAPSHOT_SCHEMA_VERSION = 1;
    public static final String NUMBER_RULE_CODE = "SCM_SUPPLIER_QUALIFICATION";
}
