package com.bory.scm.supplier.risk.constants;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

/**
 * SCM G09 供应商风险、暂停、统一业务限制及采购影响领域常量与状态机约束。
 */
public final class ScmSupplierRiskConstants
{
    public static final Set<String> ASSESSMENT_SCOPES = Set.of(
            "SUPPLIER", "SOURCE", "SOURCE_SITE", "SUPPLIER_MATERIAL");
    public static final Set<String> RISK_TARGET_TYPES = Set.of(
            "SUPPLIER", "SOURCE", "SOURCE_SITE", "SUPPLIER_MATERIAL");
    public static final Set<String> EVENT_TARGET_TYPES = Set.of(
            "SUPPLIER", "MATERIAL", "SOURCE", "SOURCE_SITE", "SUPPLIER_MATERIAL", "SUPPLY_QUALIFICATION");
    public static final Set<String> RISK_LEVELS = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    public static final Set<String> RULE_STATUSES = Set.of("DRAFT", "ACTIVE", "SUPERSEDED", "DISABLED");
    public static final Set<String> SCORING_METHODS = Set.of("SCORE", "RATIO", "LOWER_BETTER", "BOOLEAN");
    public static final Set<String> MISSING_STRATEGIES = Set.of("REVIEW_REQUIRED", "EXCLUDE", "CONSERVATIVE");
    public static final Set<String> DATA_SOURCES = Set.of("QMS", "PUR", "WMS", "FMS", "MES", "SCM", "OTHER");

    public static final String ASSESSMENT_TYPE_SCHEDULED = "SCHEDULED";
    public static final String ASSESSMENT_TYPE_EVENT_TRIGGERED = "EVENT_TRIGGERED";
    public static final String ASSESSMENT_TYPE_MANUAL = "MANUAL";
    public static final String ASSESSMENT_TYPE_DATA_CORRECTED = "DATA_CORRECTED";
    public static final Set<String> ASSESSMENT_TYPES = Set.of(ASSESSMENT_TYPE_SCHEDULED,
            ASSESSMENT_TYPE_EVENT_TRIGGERED, ASSESSMENT_TYPE_MANUAL, ASSESSMENT_TYPE_DATA_CORRECTED);

    public static final String ASSESSMENT_STATUS_CALCULATING = "CALCULATING";
    public static final String ASSESSMENT_STATUS_COMPLETED = "COMPLETED";
    public static final String ASSESSMENT_STATUS_REVIEW_REQUIRED = "REVIEW_REQUIRED";
    public static final String ASSESSMENT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String ASSESSMENT_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> ASSESSMENT_STATUSES = Set.of(ASSESSMENT_STATUS_CALCULATING,
            ASSESSMENT_STATUS_COMPLETED, ASSESSMENT_STATUS_REVIEW_REQUIRED,
            ASSESSMENT_STATUS_CONFIRMED, ASSESSMENT_STATUS_CANCELLED);

    public static final Set<String> METRIC_DATA_STATUSES = Set.of(
            "VALID", "NO_DATA", "EXCLUDED", "INVALID");

    public static final String EVENT_STATUS_OPEN = "OPEN";
    public static final String EVENT_STATUS_UNDER_ASSESSMENT = "UNDER_ASSESSMENT";
    public static final String EVENT_STATUS_ACTION_REQUIRED = "ACTION_REQUIRED";
    public static final String EVENT_STATUS_PROCESSING = "PROCESSING";
    public static final String EVENT_STATUS_RESOLVED = "RESOLVED";
    public static final String EVENT_STATUS_CLOSED = "CLOSED";
    public static final String EVENT_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> EVENT_STATUSES = Set.of(EVENT_STATUS_OPEN,
            EVENT_STATUS_UNDER_ASSESSMENT, EVENT_STATUS_ACTION_REQUIRED,
            EVENT_STATUS_PROCESSING, EVENT_STATUS_RESOLVED, EVENT_STATUS_CLOSED,
            EVENT_STATUS_CANCELLED);

    public static final Set<String> EVENT_ACTION_TYPES = Set.of("INVESTIGATE",
            "CREATE_RESTRICTION", "REQUEST_SUSPENSION", "REVIEW_PURCHASE",
            "REQUEST_CORRECTIVE_ACTION", "VERIFY_QUALIFICATION", "CLOSE", "OTHER");
    public static final Set<String> EVENT_ACTION_RESULTS = Set.of("PENDING", "IN_PROGRESS",
            "COMPLETED", "FAILED", "CANCELLED", "RECORDED");
    public static final Set<String> OPERATOR_TYPES = Set.of("INTERNAL", "SUPPLIER_PORTAL", "SYSTEM",
            "EXTERNAL");
    public static final Set<String> RESOLVED_EVENT_STATUSES = Set.of(EVENT_STATUS_RESOLVED,
            EVENT_STATUS_CLOSED, EVENT_STATUS_CANCELLED);

    public static final String SUSPENSION_STATUS_PENDING_APPROVAL = "PENDING_APPROVAL";
    public static final String SUSPENSION_STATUS_ACTIVE = "ACTIVE";
    public static final String SUSPENSION_STATUS_RELEASE_PENDING = "RELEASE_PENDING";
    public static final String SUSPENSION_STATUS_RELEASED = "RELEASED";
    public static final String SUSPENSION_STATUS_REJECTED = "REJECTED";
    public static final String SUSPENSION_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> SUSPENSION_STATUSES = Set.of(SUSPENSION_STATUS_PENDING_APPROVAL,
            SUSPENSION_STATUS_ACTIVE, SUSPENSION_STATUS_RELEASE_PENDING,
            SUSPENSION_STATUS_RELEASED, SUSPENSION_STATUS_REJECTED, SUSPENSION_STATUS_CANCELLED);
    public static final Set<String> SUSPENSION_SCOPES = Set.of("SUPPLIER", "MATERIAL", "SOURCE",
            "SOURCE_SITE", "SUPPLY_QUALIFICATION");

    public static final String RESTRICTION_STATUS_PENDING = "PENDING";
    public static final String RESTRICTION_STATUS_ACTIVE = "ACTIVE";
    public static final String RESTRICTION_STATUS_RELEASE_PENDING = "RELEASE_PENDING";
    public static final String RESTRICTION_STATUS_RELEASED = "RELEASED";
    public static final String RESTRICTION_STATUS_EXPIRED = "EXPIRED";
    public static final String RESTRICTION_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> RESTRICTION_STATUSES = Set.of(RESTRICTION_STATUS_PENDING,
            RESTRICTION_STATUS_ACTIVE, RESTRICTION_STATUS_RELEASE_PENDING,
            RESTRICTION_STATUS_RELEASED, RESTRICTION_STATUS_EXPIRED, RESTRICTION_STATUS_CANCELLED);
    public static final Set<String> RESTRICTION_TYPES = Set.of("SUPPLIER_STATUS", "RISK",
            "QUALIFICATION", "SUPPLY_QUALIFICATION", "QUALITY", "DELIVERY", "COMPLIANCE",
            "MANUAL", "OTHER");
    public static final Set<String> RESTRICTION_TARGET_TYPES = Set.of("SUPPLIER", "MATERIAL",
            "SOURCE", "SOURCE_SITE", "SUPPLIER_MATERIAL", "SUPPLY_QUALIFICATION",
            "RECEIVE_LOCATION", "BUSINESS_TYPE");
    public static final Set<String> RESTRICTION_SOURCE_TYPES = Set.of("RISK_EVENT",
            "RISK_ASSESSMENT", "RISK_RULE", "MANUAL", "QUALIFICATION", "QUALITY", "DELIVERY",
            "COMPLIANCE", "OTHER");
    public static final Set<String> RESTRICTION_ACTION_CODES = Set.of("BLOCK_NEW_PURCHASE",
            "BLOCK_ORDER_APPROVAL", "BLOCK_ORDER_CHANGE", "BLOCK_SUPPLIER_CONFIRMATION",
            "BLOCK_NEW_DELIVERY", "BLOCK_ASN", "REVIEW_REQUIRED", "WARNING_ONLY");
    public static final Set<String> BLOCKING_ACTION_CODES = Set.of("BLOCK_NEW_PURCHASE",
            "BLOCK_ORDER_APPROVAL", "BLOCK_ORDER_CHANGE", "BLOCK_SUPPLIER_CONFIRMATION",
            "BLOCK_NEW_DELIVERY", "BLOCK_ASN");

    public static final String IMPACT_STATUS_CONTINUE = "CONTINUE";
    public static final String IMPACT_STATUS_REVIEW_REQUIRED = "REVIEW_REQUIRED";
    public static final String IMPACT_STATUS_SUSPENDED = "SUSPENDED";
    public static final String IMPACT_STATUS_CANCEL_REQUIRED = "CANCEL_REQUIRED";
    public static final Set<String> IMPACT_STATUSES = Set.of(IMPACT_STATUS_CONTINUE,
            IMPACT_STATUS_REVIEW_REQUIRED, IMPACT_STATUS_SUSPENDED, IMPACT_STATUS_CANCEL_REQUIRED);

    public static final String NUMBER_RULE_ASSESSMENT = "SCM_SUPPLIER_RISK_ASSESSMENT";
    public static final String NUMBER_RULE_EVENT = "SCM_SUPPLIER_RISK_EVENT";
    public static final String NUMBER_RULE_SUSPENSION = "SCM_SUPPLIER_SUSPENSION";
    public static final String NUMBER_RULE_RESTRICTION = "SCM_SUPPLIER_BUSINESS_RESTRICTION";
    public static final String NUMBER_RULE_PURCHASE_IMPACT = "SCM_SUPPLIER_PURCHASE_IMPACT";

    public static final int SNAPSHOT_SCHEMA_VERSION = 1;
    public static final int FLAG_NO = 0;
    public static final int FLAG_YES = 1;

    private static final Map<String, Integer> LEVEL_RANK = Map.of(
            "LOW", 1, "MEDIUM", 2, "HIGH", 3, "CRITICAL", 4);

    private ScmSupplierRiskConstants()
    {
    }

    public static String requireRiskLevel(String value, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), RISK_LEVELS, label);
    }

    public static String requireTargetType(String value, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                RISK_TARGET_TYPES, label);
    }

    public static String requireEventTargetType(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                EVENT_TARGET_TYPES, "风险事件目标类型");
    }

    public static String requireAssessmentType(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                ASSESSMENT_TYPES, "评估类型");
    }

    public static String requireAssessmentStatus(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                ASSESSMENT_STATUSES, "评估状态");
    }

    public static String requireEventStatus(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                EVENT_STATUSES, "风险事件状态");
    }

    public static String requireSuspensionStatus(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                SUSPENSION_STATUSES, "暂停状态");
    }

    public static String requireSuspensionScope(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                SUSPENSION_SCOPES, "暂停范围");
    }

    public static String requireRestrictionStatus(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                RESTRICTION_STATUSES, "业务限制状态");
    }

    public static String requireActionCode(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                RESTRICTION_ACTION_CODES, "限制动作");
    }

    public static String requireImpactStatus(String value)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                IMPACT_STATUSES, "采购影响处置状态");
    }

    public static int levelRank(String level)
    {
        Integer rank = LEVEL_RANK.get(level);
        return rank == null ? 0 : rank;
    }

    public static String higherLevel(String left, String right)
    {
        if (left == null)
        {
            return right;
        }
        if (right == null)
        {
            return left;
        }
        return levelRank(right) > levelRank(left) ? right : left;
    }

    public static String levelFromScore(BigDecimal score, BigDecimal lowMaxScore,
            BigDecimal mediumMaxScore, BigDecimal highMaxScore)
    {
        BigDecimal value = score == null ? BigDecimal.ZERO : score;
        if (value.compareTo(lowMaxScore) <= 0)
        {
            return "LOW";
        }
        if (value.compareTo(mediumMaxScore) <= 0)
        {
            return "MEDIUM";
        }
        if (value.compareTo(highMaxScore) <= 0)
        {
            return "HIGH";
        }
        return "CRITICAL";
    }

    public static void validateSuspensionTransition(String fromStatus, String toStatus)
    {
        boolean allowed = switch (fromStatus)
        {
            case SUSPENSION_STATUS_PENDING_APPROVAL -> SUSPENSION_STATUS_ACTIVE.equals(toStatus)
                    || SUSPENSION_STATUS_REJECTED.equals(toStatus)
                    || SUSPENSION_STATUS_CANCELLED.equals(toStatus);
            case SUSPENSION_STATUS_ACTIVE -> SUSPENSION_STATUS_RELEASE_PENDING.equals(toStatus);
            case SUSPENSION_STATUS_RELEASE_PENDING -> SUSPENSION_STATUS_RELEASED.equals(toStatus);
            default -> false;
        };
        if (!allowed)
        {
            throw new ServiceException("暂停状态不允许从 " + fromStatus + " 变更为 " + toStatus);
        }
    }

    public static void validateRestrictionTransition(String fromStatus, String toStatus)
    {
        boolean allowed = switch (fromStatus)
        {
            case RESTRICTION_STATUS_PENDING -> RESTRICTION_STATUS_ACTIVE.equals(toStatus)
                    || RESTRICTION_STATUS_CANCELLED.equals(toStatus);
            case RESTRICTION_STATUS_ACTIVE -> RESTRICTION_STATUS_RELEASE_PENDING.equals(toStatus)
                    || RESTRICTION_STATUS_EXPIRED.equals(toStatus);
            case RESTRICTION_STATUS_RELEASE_PENDING -> RESTRICTION_STATUS_RELEASED.equals(toStatus)
                    || RESTRICTION_STATUS_EXPIRED.equals(toStatus);
            default -> false;
        };
        if (!allowed)
        {
            throw new ServiceException("业务限制状态不允许从 " + fromStatus + " 变更为 " + toStatus);
        }
    }

    public static void validateEventTransition(String fromStatus, String toStatus)
    {
        boolean allowed = switch (fromStatus)
        {
            case EVENT_STATUS_OPEN -> Set.of(EVENT_STATUS_UNDER_ASSESSMENT,
                    EVENT_STATUS_ACTION_REQUIRED, EVENT_STATUS_PROCESSING, EVENT_STATUS_CANCELLED)
                    .contains(toStatus);
            case EVENT_STATUS_UNDER_ASSESSMENT -> Set.of(EVENT_STATUS_ACTION_REQUIRED,
                    EVENT_STATUS_PROCESSING, EVENT_STATUS_RESOLVED, EVENT_STATUS_CANCELLED)
                    .contains(toStatus);
            case EVENT_STATUS_ACTION_REQUIRED -> Set.of(EVENT_STATUS_PROCESSING,
                    EVENT_STATUS_RESOLVED, EVENT_STATUS_CANCELLED).contains(toStatus);
            case EVENT_STATUS_PROCESSING -> Set.of(EVENT_STATUS_RESOLVED,
                    EVENT_STATUS_CANCELLED).contains(toStatus);
            case EVENT_STATUS_RESOLVED -> EVENT_STATUS_CLOSED.equals(toStatus);
            default -> false;
        };
        if (!allowed)
        {
            throw new ServiceException("风险事件状态不允许从 " + fromStatus + " 变更为 " + toStatus);
        }
    }
}
