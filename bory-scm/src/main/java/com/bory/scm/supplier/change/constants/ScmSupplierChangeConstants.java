package com.bory.scm.supplier.change.constants;

import java.util.Set;

/**
 * SCM G05 供应商档案变更域常量与状态机规则。
 */
public final class ScmSupplierChangeConstants
{
    private ScmSupplierChangeConstants()
    {
    }

    public static final String TYPE_NORMAL = "NORMAL";
    public static final String TYPE_IMPORTANT = "IMPORTANT";
    public static final String TYPE_HIGH_RISK = "HIGH_RISK";
    public static final Set<String> CHANGE_TYPES = Set.of(TYPE_NORMAL, TYPE_IMPORTANT, TYPE_HIGH_RISK);

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_SUBMITTED = "SUBMITTED";
    public static final String STATUS_UNDER_REVIEW = "UNDER_REVIEW";
    public static final String STATUS_RETURNED = "RETURNED";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_APPLIED = "APPLIED";
    public static final Set<String> CHANGE_STATUSES = Set.of(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_RETURNED,
            STATUS_APPROVED, STATUS_REJECTED, STATUS_CANCELLED, STATUS_APPLIED);
    public static final Set<String> EDITABLE_STATUSES = Set.of(STATUS_DRAFT, STATUS_RETURNED);
    public static final Set<String> REVIEWABLE_STATUSES = Set.of(STATUS_SUBMITTED, STATUS_UNDER_REVIEW);
    public static final Set<String> CANCELLABLE_STATUSES = Set.of(STATUS_DRAFT, STATUS_RETURNED);
    public static final Set<String> NORMAL_APPLICABLE_STATUSES = Set.of(
            STATUS_DRAFT, STATUS_RETURNED, STATUS_APPROVED);

    public static final String REVIEW_RESULT_APPROVED = "APPROVED";
    public static final String REVIEW_RESULT_REJECTED = "REJECTED";
    public static final String REVIEW_RESULT_RETURNED = "RETURNED";
    public static final Set<String> REVIEW_RESULTS = Set.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED, REVIEW_RESULT_RETURNED);

    public static final String PERMISSION_REVIEW = "supplier:change:review";
    public static final String PERMISSION_REVIEW_HIGH_RISK = "supplier:change:review:high-risk";

    public static int severity(String changeType)
    {
        if (TYPE_HIGH_RISK.equals(changeType))
        {
            return 3;
        }
        if (TYPE_IMPORTANT.equals(changeType))
        {
            return 2;
        }
        if (TYPE_NORMAL.equals(changeType))
        {
            return 1;
        }
        return 0;
    }

    public static boolean canApply(String changeType, String changeStatus)
    {
        if (changeStatus == null)
        {
            return false;
        }
        if (TYPE_NORMAL.equals(changeType))
        {
            return NORMAL_APPLICABLE_STATUSES.contains(changeStatus);
        }
        if (TYPE_IMPORTANT.equals(changeType) || TYPE_HIGH_RISK.equals(changeType))
        {
            return STATUS_APPROVED.equals(changeStatus);
        }
        return false;
    }
}
