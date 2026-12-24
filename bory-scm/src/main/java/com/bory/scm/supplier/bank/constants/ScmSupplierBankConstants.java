package com.bory.scm.supplier.bank.constants;

import java.util.Set;

/**
 * SCM G06 供应商银行账户域常量与状态机规则。
 */
public final class ScmSupplierBankConstants
{
    private ScmSupplierBankConstants()
    {
    }

    public static final int FLAG_NO = 0;
    public static final int FLAG_YES = 1;

    public static final String ACCOUNT_STATUS_PENDING = "PENDING";
    public static final String ACCOUNT_STATUS_ACTIVE = "ACTIVE";
    public static final String ACCOUNT_STATUS_SUSPENDED = "SUSPENDED";
    public static final String ACCOUNT_STATUS_CLOSED = "CLOSED";
    public static final Set<String> ACCOUNT_STATUSES = Set.of(
            ACCOUNT_STATUS_PENDING, ACCOUNT_STATUS_ACTIVE,
            ACCOUNT_STATUS_SUSPENDED, ACCOUNT_STATUS_CLOSED);

    public static final String ACCOUNT_TYPE_CORPORATE = "CORPORATE";
    public static final String ACCOUNT_TYPE_PERSONAL = "PERSONAL";
    public static final String ACCOUNT_TYPE_OTHER = "OTHER";
    public static final Set<String> ACCOUNT_TYPES = Set.of(
            ACCOUNT_TYPE_CORPORATE, ACCOUNT_TYPE_PERSONAL, ACCOUNT_TYPE_OTHER);

    public static final String USAGE_PURCHASE_PAYMENT = "PURCHASE_PAYMENT";
    public static final String USAGE_SERVICE_PAYMENT = "SERVICE_PAYMENT";
    public static final String USAGE_OUTSOURCING_PAYMENT = "OUTSOURCING_PAYMENT";
    public static final String USAGE_OTHER = "OTHER";
    public static final Set<String> ACCOUNT_USAGES = Set.of(
            USAGE_PURCHASE_PAYMENT, USAGE_SERVICE_PAYMENT,
            USAGE_OUTSOURCING_PAYMENT, USAGE_OTHER);

    public static final String VERSION_STATUS_PENDING = "PENDING";
    public static final String VERSION_STATUS_APPROVED = "APPROVED";
    public static final String VERSION_STATUS_ACTIVE = "ACTIVE";
    public static final String VERSION_STATUS_SUPERSEDED = "SUPERSEDED";
    public static final String VERSION_STATUS_REJECTED = "REJECTED";
    public static final String VERSION_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> VERSION_STATUSES = Set.of(
            VERSION_STATUS_PENDING, VERSION_STATUS_APPROVED, VERSION_STATUS_ACTIVE,
            VERSION_STATUS_SUPERSEDED, VERSION_STATUS_REJECTED, VERSION_STATUS_CANCELLED);

    public static final String VERIFICATION_UNVERIFIED = "UNVERIFIED";
    public static final String VERIFICATION_PENDING = "PENDING";
    public static final String VERIFICATION_VERIFIED = "VERIFIED";
    public static final String VERIFICATION_FAILED = "FAILED";
    public static final String VERIFICATION_EXPIRED = "EXPIRED";
    public static final Set<String> VERIFICATION_STATUSES = Set.of(
            VERIFICATION_UNVERIFIED, VERIFICATION_PENDING, VERIFICATION_VERIFIED,
            VERIFICATION_FAILED, VERIFICATION_EXPIRED);

    public static final String CHANGE_TYPE_ADD = "ADD";
    public static final String CHANGE_TYPE_MODIFY = "MODIFY";
    public static final String CHANGE_TYPE_SET_PRIMARY = "SET_PRIMARY";
    public static final String CHANGE_TYPE_SUSPEND = "SUSPEND";
    public static final String CHANGE_TYPE_RESTORE = "RESTORE";
    public static final String CHANGE_TYPE_CLOSE = "CLOSE";
    public static final Set<String> CHANGE_TYPES = Set.of(
            CHANGE_TYPE_ADD, CHANGE_TYPE_MODIFY, CHANGE_TYPE_SET_PRIMARY,
            CHANGE_TYPE_SUSPEND, CHANGE_TYPE_RESTORE, CHANGE_TYPE_CLOSE);
    public static final Set<String> ACCOUNT_DATA_CHANGE_TYPES = Set.of(CHANGE_TYPE_ADD, CHANGE_TYPE_MODIFY);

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
    public static final Set<String> IN_FLIGHT_STATUSES = Set.of(
            STATUS_SUBMITTED, STATUS_UNDER_REVIEW, STATUS_APPROVED);

    public static final String REVIEW_RESULT_APPROVED = "APPROVED";
    public static final String REVIEW_RESULT_REJECTED = "REJECTED";
    public static final String REVIEW_RESULT_RETURNED = "RETURNED";
    public static final Set<String> REVIEW_RESULTS = Set.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED, REVIEW_RESULT_RETURNED);
}
