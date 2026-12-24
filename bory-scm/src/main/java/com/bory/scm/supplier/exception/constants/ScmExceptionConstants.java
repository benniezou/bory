package com.bory.scm.supplier.exception.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmExceptionConstants
{
    private ScmExceptionConstants()
    {
    }

    public static final String NUMBER_RULE_EXCEPTION = "SCM_EXCEPTION";
    public static final String NUMBER_RULE_NOTIFICATION = "SCM_NOTIFICATION";

    public static final Set<String> SEVERITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    public static final Set<String> RULE_STATUSES = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> EXCEPTION_STATUSES = Set.of("OPEN", "ACKNOWLEDGED",
            "IN_PROGRESS", "PENDING_CONFIRM", "RESOLVED", "CLOSED", "CANCELLED");
    public static final Set<String> CLOSED_EXCEPTION_STATUSES = Set.of("CLOSED", "CANCELLED");
    public static final Set<String> ASSIGNEE_TYPES = Set.of("INTERNAL", "SUPPLIER", "THIRD_PARTY");
    public static final Set<String> ASSIGNMENT_STATUSES = Set.of("ASSIGNED", "ACCEPTED",
            "COMPLETED", "CANCELLED");
    public static final Set<String> ACTION_TYPES = Set.of("COMMENT", "INVESTIGATION",
            "CONTAINMENT", "CORRECTION", "VERIFICATION", "OTHER");
    public static final Set<String> OPERATOR_TYPES = Set.of("INTERNAL", "SUPPLIER",
            "THIRD_PARTY", "SYSTEM");
    public static final Set<String> ESCALATION_TYPES = Set.of("TIMEOUT", "MANUAL",
            "SEVERITY_UPGRADE");
    public static final Set<String> ESCALATION_NOTIFICATION_STATUSES = Set.of("PENDING", "SENT",
            "FAILED", "CANCELLED");
    public static final Set<String> RELATION_TYPES = Set.of("RELATED", "CAUSED_BY", "DUPLICATE",
            "FOLLOW_UP");
    public static final Set<String> PRIORITIES = Set.of("LOW", "NORMAL", "HIGH", "URGENT");
    public static final Set<String> NOTIFICATION_STATUSES = Set.of("PENDING", "PUBLISHED",
            "CANCELLED");

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), allowed,
                label);
    }

    public static String requireText(String value, String label)
    {
        String text = ScmSupplierConstants.trimToNull(value);
        if (text == null)
        {
            throw new ServiceException(label);
        }
        return text;
    }

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
