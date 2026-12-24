package com.bory.scm.supplier.improvement.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierImprovementConstants
{
    private ScmSupplierImprovementConstants()
    {
    }

    public static final String NUMBER_RULE_PLAN = "SCM_SUPPLIER_IMPROVEMENT_PLAN";
    public static final String NUMBER_RULE_VERIFICATION = "SCM_SUPPLIER_IMPROVEMENT_VERIFICATION";

    public static final String PLAN_IN_PROGRESS = "IN_PROGRESS";
    public static final String PLAN_PENDING_VERIFICATION = "PENDING_VERIFICATION";
    public static final String PLAN_COMPLETED = "COMPLETED";
    public static final String PLAN_CLOSED = "CLOSED";
    public static final String PLAN_CANCELLED = "CANCELLED";
    public static final Set<String> PLAN_STATUSES = Set.of(PLAN_IN_PROGRESS, PLAN_PENDING_VERIFICATION,
            PLAN_COMPLETED, PLAN_CLOSED, PLAN_CANCELLED);

    public static final String ACTION_PENDING = "PENDING";
    public static final String ACTION_SUBMITTED = "SUBMITTED";
    public static final String ACTION_REWORK_REQUIRED = "REWORK_REQUIRED";
    public static final String ACTION_COMPLETED = "COMPLETED";
    public static final String ACTION_CANCELLED = "CANCELLED";
    public static final Set<String> ACTION_STATUSES = Set.of(ACTION_PENDING, ACTION_SUBMITTED,
            ACTION_REWORK_REQUIRED, ACTION_COMPLETED, ACTION_CANCELLED);

    public static final Set<String> IMPROVEMENT_TYPES = Set.of("QUALITY", "DELIVERY", "COST", "SERVICE",
            "PERFORMANCE", "RISK", "COMPLIANCE", "CONTINUITY");
    public static final Set<String> SOURCE_TYPES = Set.of("PERFORMANCE_ASSESSMENT", "RISK_EVENT",
            "QUALITY_EXCEPTION", "DELIVERY_EXCEPTION", "MANUAL", "AUDIT_FINDING");
    public static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "URGENT");
    public static final Set<String> RESPONSIBLE_TYPES = Set.of("INTERNAL", "SUPPLIER", "THIRD_PARTY");

    public static final String RESULT_PASS = "PASS";
    public static final String RESULT_FAIL = "FAIL";
    public static final String RESULT_PARTIAL = "PARTIAL";
    public static final String RESULT_PENDING = "PENDING";
    public static final Set<String> VERIFICATION_RESULTS = Set.of(RESULT_PASS, RESULT_FAIL,
            RESULT_PARTIAL, RESULT_PENDING);
    public static final Set<String> VERIFICATION_TYPES = Set.of("DOCUMENT", "DATA", "SAMPLE", "ON_SITE",
            "TRIAL_PRODUCTION", "QUALITY_RESULT");

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), allowed, label);
    }
}
