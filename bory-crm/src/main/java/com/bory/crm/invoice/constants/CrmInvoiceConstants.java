package com.bory.crm.invoice.constants;

import java.util.Set;

/**
 * CRM-06 发票管理枚举常量、权限码与编号规则（口径以 20261222_crm_06_invoice.sql 为准）。
 */
public final class CrmInvoiceConstants
{
    private CrmInvoiceConstants()
    {
    }

    public static final String PERMISSION_READ = "crm:invoice:list";
    public static final String PERMISSION_APPROVE = "crm:invoice:approve";
    public static final String NUMBER_RULE = "CRM_INVOICE_APPLICATION";

    public static final String DEL_FLAG_NORMAL = "0";
    public static final String DEL_FLAG_DELETED = "2";
    public static final int INITIAL_VERSION = 1;
    public static final int SCALE = 6;

    public static final int TAX_EXCLUDED = 0;
    public static final int TAX_INCLUDED = 1;

    public static final String APPLICATION_TYPE_NORMAL = "NORMAL";
    public static final String APPLICATION_TYPE_RED = "RED";
    public static final String APPLICATION_TYPE_OTHER = "OTHER";
    public static final Set<String> APPLICATION_TYPES = Set.of(APPLICATION_TYPE_NORMAL, APPLICATION_TYPE_RED,
            APPLICATION_TYPE_OTHER);

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_SUBMITTED = "SUBMITTED";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> APPLICATION_STATUSES = Set.of(STATUS_DRAFT, STATUS_SUBMITTED, STATUS_APPROVED,
            STATUS_REJECTED, STATUS_CANCELLED);

    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_APPROVE = "APPROVE";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_WITHDRAW = "WITHDRAW";
    public static final Set<String> APPROVAL_ACTIONS = Set.of(ACTION_SUBMIT, ACTION_APPROVE, ACTION_REJECT,
            ACTION_WITHDRAW);

    public static final String TITLE_TYPE_COMPANY = "COMPANY";
    public static final String TITLE_TYPE_PERSON = "PERSON";
    public static final Set<String> INVOICE_TITLE_TYPES = Set.of(TITLE_TYPE_COMPANY, TITLE_TYPE_PERSON);

    public static final String DIRECTION_NORMAL = "NORMAL";
    public static final String DIRECTION_RED = "RED";
    public static final Set<String> INVOICE_DIRECTIONS = Set.of(DIRECTION_NORMAL, DIRECTION_RED);

    public static final String INVOICE_STATUS_ISSUED = "ISSUED";
    public static final String INVOICE_STATUS_RED_ISSUED = "RED_ISSUED";
    public static final String INVOICE_STATUS_VOIDED = "VOIDED";
    public static final String INVOICE_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> INVOICE_STATUSES = Set.of(INVOICE_STATUS_ISSUED, INVOICE_STATUS_RED_ISSUED,
            INVOICE_STATUS_VOIDED, INVOICE_STATUS_CANCELLED);

    public static final String SYNC_STATUS_PENDING = "PENDING";
    public static final String SYNC_STATUS_SUCCESS = "SUCCESS";
    public static final String SYNC_STATUS_FAILED = "FAILED";
    public static final Set<String> SYNC_STATUSES = Set.of(SYNC_STATUS_PENDING, SYNC_STATUS_SUCCESS,
            SYNC_STATUS_FAILED);

    public static final String BIZ_TYPE_INVOICE = "INVOICE";
    public static final String BIZ_TYPE_CONTRACT = "CONTRACT";
    public static final String BIZ_TYPE_RECEIVABLE = "RECEIVABLE";
    public static final String BIZ_TYPE_RECEIVABLE_PLAN = "RECEIVABLE_PLAN";
}
