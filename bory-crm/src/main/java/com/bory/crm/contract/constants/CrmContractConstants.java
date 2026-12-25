package com.bory.crm.contract.constants;

import java.util.Set;

/**
 * CRM-04 销售合同固定枚举、权限码与编号规则常量。
 */
public final class CrmContractConstants
{
    private CrmContractConstants()
    {
    }

    public static final String PERM_LIST = "crm:contract:list";
    public static final String PERM_ADD = "crm:contract:add";
    public static final String PERM_EDIT = "crm:contract:edit";
    public static final String PERM_APPROVE = "crm:contract:approve";
    public static final String PERM_CHANGE = "crm:contract:change";

    public static final String RULE_CONTRACT = "CRM_CONTRACT";
    public static final String RULE_CONTRACT_CHANGE = "CRM_CONTRACT_CHANGE";

    public static final String DEL_NORMAL = "0";

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_PENDING_SIGNATURE = "PENDING_SIGNATURE";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_TERMINATED = "TERMINATED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_EXPIRED = "EXPIRED";

    public static final Set<String> CONTRACT_STATUSES = Set.of(
            STATUS_DRAFT, STATUS_PENDING_APPROVAL, STATUS_APPROVED, STATUS_PENDING_SIGNATURE,
            STATUS_ACTIVE, STATUS_COMPLETED, STATUS_TERMINATED, STATUS_CANCELLED, STATUS_EXPIRED);

    public static final String TYPE_SALES = "SALES";
    public static final Set<String> CONTRACT_TYPES = Set.of(TYPE_SALES, "OTHER");

    public static final String CHANGE_DRAFT = "DRAFT";
    public static final String CHANGE_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String CHANGE_APPROVED = "APPROVED";
    public static final String CHANGE_REJECTED = "REJECTED";
    public static final String CHANGE_APPLIED = "APPLIED";
    public static final String CHANGE_CANCELLED = "CANCELLED";

    public static final Set<String> CHANGE_STATUSES = Set.of(
            CHANGE_DRAFT, CHANGE_PENDING_APPROVAL, CHANGE_APPROVED, CHANGE_REJECTED,
            CHANGE_APPLIED, CHANGE_CANCELLED);

    public static final String CHANGE_TYPE_AMOUNT = "AMOUNT";
    public static final String CHANGE_TYPE_QUANTITY = "QUANTITY";
    public static final String CHANGE_TYPE_PRICE = "PRICE";
    public static final String CHANGE_TYPE_DELIVERY = "DELIVERY";
    public static final String CHANGE_TYPE_PAYMENT = "PAYMENT";
    public static final String CHANGE_TYPE_TERMS = "TERMS";
    public static final String CHANGE_TYPE_OTHER = "OTHER";

    public static final Set<String> CHANGE_TYPES = Set.of(
            CHANGE_TYPE_AMOUNT, CHANGE_TYPE_QUANTITY, CHANGE_TYPE_PRICE, CHANGE_TYPE_DELIVERY,
            CHANGE_TYPE_PAYMENT, CHANGE_TYPE_TERMS, CHANGE_TYPE_OTHER);

    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_REMOVE = "REMOVE";
    public static final Set<String> CHANGE_ACTIONS = Set.of(ACTION_ADD, ACTION_UPDATE, ACTION_REMOVE);

    public static final String APPROVAL_SUBMIT = "SUBMIT";
    public static final String APPROVAL_APPROVE = "APPROVE";
    public static final String APPROVAL_REJECT = "REJECT";
    public static final String APPROVAL_WITHDRAW = "WITHDRAW";
    public static final Set<String> APPROVAL_ACTIONS = Set.of(
            APPROVAL_SUBMIT, APPROVAL_APPROVE, APPROVAL_REJECT, APPROVAL_WITHDRAW);

    public static final String QUOTE_VERSION_CONFIRMED = "CONFIRMED";
}
