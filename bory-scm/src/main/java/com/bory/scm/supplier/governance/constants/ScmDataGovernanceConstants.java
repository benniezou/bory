package com.bory.scm.supplier.governance.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;

/**
 * SCM G20 数据权限、对账、状态审计及数据保留常量与领域值校验。
 */
public final class ScmDataGovernanceConstants
{
    private ScmDataGovernanceConstants()
    {
    }

    public static final String NUMBER_RULE_RECONCILIATION = "SCM_RECONCILIATION_TASK";

    public static final String PORTAL_BUSINESS_DOMAIN = "SUPPLIER_PORTAL";

    public static final Set<String> SCOPE_MODES = Set.of(
            "ALL", "ASSIGNED", "DEPARTMENT", "DEPARTMENT_AND_CHILDREN", "SUPPLIER", "CUSTOM");
    public static final Set<String> RULE_STATUSES = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> INCLUDE_EXCLUDES = Set.of("INCLUDE", "EXCLUDE");
    public static final Set<String> PRINCIPAL_TYPES = Set.of(
            "USER", "ROLE", "DEPARTMENT", "PORTAL_IDENTITY");
    public static final String ASSIGNMENT_ACTIVE = "ACTIVE";
    public static final String ASSIGNMENT_REVOKED = "REVOKED";
    public static final Set<String> ASSIGNMENT_STATUSES = Set.of(ASSIGNMENT_ACTIVE, ASSIGNMENT_REVOKED);

    public static final Set<String> RECONCILIATION_TYPES = Set.of(
            "SUPPLIER_MASTER", "PURCHASE_ORDER", "ORDER_LINE", "ASN_RECEIPT", "QUALITY_ISSUE",
            "OUTSOURCING", "EVENT_SYNC", "SUPPLIER_STATUS");
    public static final Set<String> EXECUTION_MODES = Set.of(
            "MANUAL", "SCHEDULED", "EVENT_TRIGGERED");
    public static final Set<String> TASK_STATUSES = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> COMPARISON_STATUSES = Set.of(
            "MATCH", "SOURCE_MISSING", "TARGET_MISSING", "DATA_DIFFERENT", "VERSION_CONFLICT",
            "PROCESSING_ERROR");
    public static final String PROCESSING_NONE = "NONE";
    public static final String PROCESSING_OPEN = "OPEN";
    public static final String PROCESSING_RESOLVED = "RESOLVED";
    public static final String PROCESSING_IGNORED = "IGNORED";
    public static final Set<String> PROCESSING_STATUSES = Set.of(
            PROCESSING_NONE, PROCESSING_OPEN, PROCESSING_RESOLVED, PROCESSING_IGNORED);
    public static final Set<String> RESOLUTION_TYPES = Set.of(
            "RETRY_SYNC", "REBUILD_SNAPSHOT", "SOURCE_CORRECTION", "MANUAL_CONFIRM",
            "IGNORE_WITH_REASON");

    public static final Set<String> OPERATOR_TYPES = Set.of(
            "INTERNAL", "SUPPLIER", "THIRD_PARTY", "SYSTEM");

    public static final Set<String> RETENTION_TYPES = Set.of(
            "PERMANENT", "FIXED_DAYS", "CONDITIONAL");
    public static final Set<String> POLICY_STATUSES = Set.of("ACTIVE", "INACTIVE");

    public static String requireText(String value, String message)
    {
        if (StringUtils.isBlank(value))
        {
            throw new ServiceException(message);
        }
        return value.trim();
    }

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        if (value == null || !allowed.contains(value))
        {
            throw new ServiceException(label + "不合法：" + value);
        }
        return value;
    }

    public static Long requireOperator(Long value)
    {
        if (value == null || value <= 0)
        {
            throw new ServiceException("操作人不能为空");
        }
        return value;
    }

    public static void requireEffectiveWindow(java.time.LocalDateTime effectiveAt,
            java.time.LocalDateTime expireAt, String label)
    {
        if (effectiveAt == null)
        {
            throw new ServiceException(label + "生效时间不能为空");
        }
        if (expireAt != null && !expireAt.isAfter(effectiveAt))
        {
            throw new ServiceException(label + "失效时间必须晚于生效时间");
        }
    }
}
