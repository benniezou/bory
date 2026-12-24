package com.bory.crm.receivable.constants;

import java.util.Set;

/**
 * CRM-05 应收与回款固定枚举与口径常量（与 20261222_crm_05_receivable.sql 字段注释一致）。
 */
public final class ReceivableConstants
{
    private ReceivableConstants()
    {
    }

    public static final String PERMISSION_READ = "crm:receivable:list";
    public static final String PERMISSION_ADJUST = "crm:receivable:adjust";

    public static final String RULE_RECEIVABLE_PLAN = "CRM_RECEIVABLE_PLAN";
    public static final String RULE_RECEIVABLE_ADJUSTMENT = "CRM_RECEIVABLE_ADJUSTMENT";
    public static final String RULE_PAYMENT = "CRM_PAYMENT";
    public static final String RULE_COLLECTION_FOLLOWUP = "CRM_COLLECTION_FOLLOWUP";

    public static final String PLAN_STATUS_DRAFT = "DRAFT";
    public static final String PLAN_STATUS_ACTIVE = "ACTIVE";
    public static final String PLAN_STATUS_COMPLETED = "COMPLETED";
    public static final String PLAN_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> PLAN_STATUS = Set.of(PLAN_STATUS_DRAFT, PLAN_STATUS_ACTIVE,
            PLAN_STATUS_COMPLETED, PLAN_STATUS_CANCELLED);

    public static final String ADJUST_STATUS_DRAFT = "DRAFT";
    public static final String ADJUST_STATUS_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String ADJUST_STATUS_APPROVED = "APPROVED";
    public static final String ADJUST_STATUS_REJECTED = "REJECTED";
    public static final String ADJUST_STATUS_APPLIED = "APPLIED";
    public static final String ADJUST_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> ADJUST_STATUS = Set.of(ADJUST_STATUS_DRAFT, ADJUST_STATUS_PENDING_APPROVAL,
            ADJUST_STATUS_APPROVED, ADJUST_STATUS_REJECTED, ADJUST_STATUS_APPLIED, ADJUST_STATUS_CANCELLED);

    public static final String PAYMENT_STATUS_DRAFT = "DRAFT";
    public static final String PAYMENT_STATUS_SUBMITTED = "SUBMITTED";
    public static final String PAYMENT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String PAYMENT_STATUS_REJECTED = "REJECTED";
    public static final String PAYMENT_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> PAYMENT_STATUS = Set.of(PAYMENT_STATUS_DRAFT, PAYMENT_STATUS_SUBMITTED,
            PAYMENT_STATUS_CONFIRMED, PAYMENT_STATUS_REJECTED, PAYMENT_STATUS_CANCELLED);

    /** 客户申报付款方式字典白名单（crm_payment_method 初始化基线）。 */
    public static final Set<String> PAYMENT_METHOD = Set.of("BANK_TRANSFER", "CHEQUE", "BANK_ACCEPTANCE",
            "COMMERCIAL_ACCEPTANCE", "CASH", "OTHER");

    public static final String FOLLOWUP_STATUS_PENDING = "PENDING";
    public static final String FOLLOWUP_STATUS_COMPLETED = "COMPLETED";
    public static final String FOLLOWUP_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> FOLLOWUP_STATUS = Set.of(FOLLOWUP_STATUS_PENDING, FOLLOWUP_STATUS_COMPLETED,
            FOLLOWUP_STATUS_CANCELLED);

    /** 催收跟进方式固定枚举（crm_collection_followup_type）。 */
    public static final Set<String> FOLLOWUP_TYPE = Set.of("PHONE", "EMAIL", "VISIT", "ONLINE", "OTHER");

    public static final String SYNC_STATUS_PENDING = "PENDING";
    public static final String SYNC_STATUS_SUCCESS = "SUCCESS";
    public static final String SYNC_STATUS_FAILED = "FAILED";
    public static final Set<String> SYNC_STATUS = Set.of(SYNC_STATUS_PENDING, SYNC_STATUS_SUCCESS,
            SYNC_STATUS_FAILED);
}
