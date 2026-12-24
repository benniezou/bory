package com.bory.crm.common.support;

import java.util.Set;

/**
 * CRM 固定枚举取值集合（与 DDL 字段注释和 crm_* 字典种子保持一致）。
 */
public final class CrmOptionSets
{
    private CrmOptionSets()
    {
    }

    public static final Set<String> CUSTOMER_TYPE = Set.of("ENTERPRISE", "INDIVIDUAL", "GOVERNMENT", "OTHER");
    public static final Set<String> CUSTOMER_STATUS = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> CONTACT_STATUS = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> CONTACT_DECISION_ROLE = Set.of("DECISION", "TECHNICAL", "PURCHASING", "FINANCE", "USER", "OTHER");
    public static final Set<String> CONTACT_PREFERRED_METHOD = Set.of("PHONE", "EMAIL", "WECHAT", "OTHER");
    public static final Set<String> ADDRESS_TYPE = Set.of("REGISTERED", "OFFICE", "SHIPPING", "BILLING", "FACTORY", "OTHER");
    public static final Set<String> ADDRESS_STATUS = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> PLAN_TYPE = Set.of("VISIT", "CALL", "MEETING", "EMAIL", "ONLINE", "OTHER");
    public static final Set<String> PLAN_PRIORITY = Set.of("LOW", "NORMAL", "HIGH", "URGENT");
    public static final Set<String> PLAN_STATUS = Set.of("PENDING", "IN_PROGRESS", "COMPLETED", "CANCELLED");
    public static final Set<String> ACTIVITY_TYPE = Set.of("VISIT", "CALL", "MEETING", "EMAIL", "ONLINE", "OTHER");
    public static final Set<String> ACTIVITY_DIRECTION = Set.of("OUTBOUND", "INBOUND");
    public static final Set<String> ACTIVITY_STATUS = Set.of("NORMAL", "VOIDED");
    public static final Set<String> ACTIVITY_CONTACT_ROLE = Set.of("PRIMARY", "ATTENDEE", "DECISION", "TECHNICAL", "OTHER");
    public static final Set<String> ACTIVITY_EMPLOYEE_ROLE = Set.of("OWNER", "ATTENDEE", "ASSISTANT", "OTHER");
}
