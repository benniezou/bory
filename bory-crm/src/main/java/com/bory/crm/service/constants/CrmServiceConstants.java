package com.bory.crm.service.constants;

import java.util.Set;

/**
 * CRM-07 客户服务固定枚举、编号规则与权限常量（与 DDL / 字典种子保持一致）。
 */
public final class CrmServiceConstants
{
    private CrmServiceConstants()
    {
    }

    public static final String NUMBER_RULE_TICKET = "CRM_SERVICE_TICKET";

    public static final String PERMISSION_READ = "crm:service:list";
    public static final String PERMISSION_ASSIGN = "crm:service:assign";
    public static final String PERMISSION_PROCESS = "crm:service:process";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_ACCEPTED = "ACCEPTED";
    public static final String STATUS_ASSIGNED = "ASSIGNED";
    public static final String STATUS_PROCESSING = "PROCESSING";
    public static final String STATUS_WAITING_CUSTOMER = "WAITING_CUSTOMER";
    public static final String STATUS_WAITING_INTERNAL = "WAITING_INTERNAL";
    public static final String STATUS_RESOLVED = "RESOLVED";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final Set<String> TICKET_STATUS = Set.of(STATUS_PENDING, STATUS_ACCEPTED, STATUS_ASSIGNED,
            STATUS_PROCESSING, STATUS_WAITING_CUSTOMER, STATUS_WAITING_INTERNAL, STATUS_RESOLVED, STATUS_CLOSED,
            STATUS_CANCELLED);

    public static final Set<String> TICKET_TYPE = Set.of("QUALITY", "DELIVERY", "TECHNICAL", "AFTER_SALES",
            "COMPLAINT", "RETURN", "EXCHANGE", "OTHER");

    public static final Set<String> PROBLEM_PRIORITY = Set.of("LOW", "NORMAL", "HIGH", "URGENT");

    public static final String DEFAULT_PRIORITY = "NORMAL";

    public static final String PROCESS_TYPE_SOLUTION = "SOLUTION";
    public static final String PROCESS_TYPE_FOLLOWUP = "FOLLOWUP";

    public static final Set<String> PROCESS_TYPE = Set.of("COMMUNICATION", "INVESTIGATION", PROCESS_TYPE_SOLUTION,
            PROCESS_TYPE_FOLLOWUP, "OTHER");

    public static final String DEFAULT_PROCESS_TYPE = "OTHER";

    public static final Set<String> SATISFACTION_LEVEL = Set.of("VERY_SATISFIED", "SATISFIED", "NEUTRAL",
            "DISSATISFIED");

    public static final int FLAG_NO = 0;
    public static final int FLAG_YES = 1;
    public static final int MIN_SATISFACTION_SCORE = 0;
    public static final int MAX_SATISFACTION_SCORE = 10;
}
