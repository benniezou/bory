package com.bory.crm.quote;

import java.util.Set;

/**
 * 销售报价模块常量与状态白名单。
 * 说明：不修改 CrmOptionSets，本模块相关枚举常量统一维护在此。
 */
public final class CrmQuoteConstants
{
    private CrmQuoteConstants()
    {
    }

    /** 报价单号生成规则 */
    public static final String RULE_QUOTE_NO = "CRM_QUOTE";

    /** 报价版本编码生成规则 */
    public static final String RULE_QUOTE_VERSION = "CRM_QUOTE_VERSION";

    /** 报价单状态：草稿 */
    public static final String QUOTE_STATUS_DRAFT = "DRAFT";

    /** 报价单状态：生效/进行中 */
    public static final String QUOTE_STATUS_ACTIVE = "ACTIVE";

    /** 报价单状态：关闭 */
    public static final String QUOTE_STATUS_CLOSED = "CLOSED";

    /** 报价单状态白名单 */
    public static final Set<String> QUOTE_STATUSES = Set.of(
            QUOTE_STATUS_DRAFT, QUOTE_STATUS_ACTIVE, QUOTE_STATUS_CLOSED);

    /** 报价版本状态：草稿 */
    public static final String VERSION_STATUS_DRAFT = "DRAFT";

    /** 报价版本状态：已提交 */
    public static final String VERSION_STATUS_SUBMITTED = "SUBMITTED";

    /** 报价版本状态：已确认 */
    public static final String VERSION_STATUS_CONFIRMED = "CONFIRMED";

    /** 报价版本状态：已拒绝 */
    public static final String VERSION_STATUS_REJECTED = "REJECTED";

    /** 报价版本状态：已过期 */
    public static final String VERSION_STATUS_EXPIRED = "EXPIRED";

    /** 报价版本状态白名单 */
    public static final Set<String> VERSION_STATUSES = Set.of(
            VERSION_STATUS_DRAFT, VERSION_STATUS_SUBMITTED, VERSION_STATUS_CONFIRMED,
            VERSION_STATUS_REJECTED, VERSION_STATUS_EXPIRED);

    /** 客户反馈：未发送 */
    public static final String CUSTOMER_FEEDBACK_NOT_SENT = "NOT_SENT";

    /** 客户反馈：待反馈 */
    public static final String CUSTOMER_FEEDBACK_PENDING = "PENDING";

    /** 客户反馈：已接受 */
    public static final String CUSTOMER_FEEDBACK_ACCEPTED = "ACCEPTED";

    /** 客户反馈：已拒绝 */
    public static final String CUSTOMER_FEEDBACK_REJECTED = "REJECTED";

    /** 客户反馈：要求修改 */
    public static final String CUSTOMER_FEEDBACK_REVISION_REQUESTED = "REVISION_REQUESTED";

    /** 客户反馈白名单 */
    public static final Set<String> CUSTOMER_FEEDBACKS = Set.of(
            CUSTOMER_FEEDBACK_NOT_SENT, CUSTOMER_FEEDBACK_PENDING, CUSTOMER_FEEDBACK_ACCEPTED,
            CUSTOMER_FEEDBACK_REJECTED, CUSTOMER_FEEDBACK_REVISION_REQUESTED);

    /** 审批状态：无需审批 */
    public static final String APPROVAL_STATUS_NOT_REQUIRED = "NOT_REQUIRED";

    /** 审批状态：待审批 */
    public static final String APPROVAL_STATUS_PENDING = "PENDING";

    /** 审批状态：已通过 */
    public static final String APPROVAL_STATUS_APPROVED = "APPROVED";

    /** 审批状态：已驳回 */
    public static final String APPROVAL_STATUS_REJECTED = "REJECTED";

    /** 审批状态白名单 */
    public static final Set<String> APPROVAL_STATUSES = Set.of(
            APPROVAL_STATUS_NOT_REQUIRED, APPROVAL_STATUS_PENDING,
            APPROVAL_STATUS_APPROVED, APPROVAL_STATUS_REJECTED);

    /** 审批动作：提交 */
    public static final String APPROVAL_ACTION_SUBMIT = "SUBMIT";

    /** 审批动作：通过 */
    public static final String APPROVAL_ACTION_APPROVE = "APPROVE";

    /** 审批动作：拒绝 */
    public static final String APPROVAL_ACTION_REJECT = "REJECT";

    /** 审批动作：撤回 */
    public static final String APPROVAL_ACTION_WITHDRAW = "WITHDRAW";

    /** 审批动作白名单 */
    public static final Set<String> APPROVAL_ACTIONS = Set.of(
            APPROVAL_ACTION_SUBMIT, APPROVAL_ACTION_APPROVE,
            APPROVAL_ACTION_REJECT, APPROVAL_ACTION_WITHDRAW);

    /** 发送方式白名单（字典 crm_send_method） */
    public static final Set<String> SEND_METHODS = Set.of("EMAIL", "FAX", "WECHAT", "OTHER");

    /** 标识：否 */
    public static final int FLAG_NO = 0;

    /** 标识：是 */
    public static final int FLAG_YES = 1;

    /** 权限：报价查询 */
    public static final String PERMISSION_LIST = "crm:quote:list";

    /** 权限：报价提交维护 */
    public static final String PERMISSION_SUBMIT = "crm:quote:submit";

    /** 权限：客户确认 */
    public static final String PERMISSION_CONFIRM = "crm:quote:confirm";
}
