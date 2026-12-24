package com.bory.scm.supplier.admission.constants;

import java.util.Map;
import java.util.Set;

/**
 * SCM G04 供应商准入域常量与状态机规则。
 */
public final class ScmSupplierAdmissionConstants
{
    private ScmSupplierAdmissionConstants()
    {
    }

    public static final String APPLICANT_INTERNAL = "INTERNAL";
    public static final String APPLICANT_PORTAL = "PORTAL";
    public static final Set<String> APPLICANT_TYPES = Set.of(APPLICANT_INTERNAL, APPLICANT_PORTAL);

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_SUBMITTED = "SUBMITTED";
    public static final String STATUS_UNDER_REVIEW = "UNDER_REVIEW";
    public static final String STATUS_RETURNED = "RETURNED";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_WITHDRAWN = "WITHDRAWN";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> ADMISSION_STATUSES = Set.of(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_RETURNED,
            STATUS_APPROVED, STATUS_REJECTED, STATUS_WITHDRAWN, STATUS_CANCELLED);
    public static final Set<String> ACTIVE_ADMISSION_STATUSES = Set.of(
            STATUS_DRAFT, STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_RETURNED);
    public static final Set<String> EDITABLE_STATUSES = Set.of(STATUS_DRAFT, STATUS_RETURNED);
    public static final Set<String> REVIEWABLE_STATUSES = Set.of(STATUS_SUBMITTED, STATUS_UNDER_REVIEW);
    public static final Set<String> WITHDRAWABLE_STATUSES = Set.of(
            STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_RETURNED);
    public static final Set<String> CANCELLABLE_STATUSES = Set.of(STATUS_DRAFT, STATUS_RETURNED);

    public static final String REVIEW_RESULT_APPROVED = "APPROVED";
    public static final String REVIEW_RESULT_REJECTED = "REJECTED";
    public static final String REVIEW_RESULT_RETURNED = "RETURNED";
    public static final String REVIEW_RESULT_WITHDRAWN = "WITHDRAWN";
    public static final String REVIEW_RESULT_CANCELLED = "CANCELLED";
    public static final Set<String> REVIEW_RESULTS = Set.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED, REVIEW_RESULT_RETURNED);
    public static final Set<String> ALL_REVIEW_RESULTS = Set.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED, REVIEW_RESULT_RETURNED,
            REVIEW_RESULT_WITHDRAWN, REVIEW_RESULT_CANCELLED);

    public static final String RULE_STATUS_DRAFT = "DRAFT";
    public static final String RULE_STATUS_ACTIVE = "ACTIVE";
    public static final String RULE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> RULE_STATUSES = Set.of(
            RULE_STATUS_DRAFT, RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE);

    public static final int MAX_REVIEW_LEVEL_LIMIT = 2;

    private static final Map<String, Set<String>> ADMISSION_TRANSITIONS = Map.of(
            STATUS_DRAFT, Set.of(STATUS_DRAFT, STATUS_SUBMITTED, STATUS_CANCELLED),
            STATUS_SUBMITTED, Set.of(STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_RETURNED,
                    STATUS_APPROVED, STATUS_REJECTED, STATUS_WITHDRAWN),
            STATUS_UNDER_REVIEW, Set.of(STATUS_UNDER_REVIEW, STATUS_RETURNED, STATUS_APPROVED,
                    STATUS_REJECTED, STATUS_WITHDRAWN),
            STATUS_RETURNED, Set.of(STATUS_RETURNED, STATUS_SUBMITTED, STATUS_WITHDRAWN, STATUS_CANCELLED),
            STATUS_APPROVED, Set.of(STATUS_APPROVED),
            STATUS_REJECTED, Set.of(STATUS_REJECTED),
            STATUS_WITHDRAWN, Set.of(STATUS_WITHDRAWN),
            STATUS_CANCELLED, Set.of(STATUS_CANCELLED));

    public static boolean canTransition(String from, String to)
    {
        if (from == null || to == null)
        {
            return false;
        }
        Set<String> targets = ADMISSION_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }
}
