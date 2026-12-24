package com.bory.scm.supplier.management.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierManagementConstants
{
    private ScmSupplierManagementConstants()
    {
    }

    public static final Set<String> TAG_STATUSES = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> TAG_SOURCE_TYPES = Set.of("MANUAL", "PERFORMANCE_ASSESSMENT",
            "RISK_EVENT", "IMPROVEMENT_PLAN", "SYSTEM");

    public static final String CHANGE_PENDING = "PENDING_APPROVAL";
    public static final String CHANGE_EFFECTIVE = "EFFECTIVE";
    public static final String CHANGE_REJECTED = "REJECTED";
    public static final String CHANGE_CANCELLED = "CANCELLED";
    public static final Set<String> CHANGE_STATUSES = Set.of(CHANGE_PENDING, CHANGE_EFFECTIVE,
            CHANGE_REJECTED, CHANGE_CANCELLED);

    public static final String NUMBER_RULE_LEVEL_CHANGE = "SCM_SUPPLIER_MANAGEMENT_LEVEL_CHANGE";

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }

    public static int levelRank(String level)
    {
        if ("STRATEGIC".equals(level))
        {
            return 3;
        }
        if ("KEY".equals(level))
        {
            return 2;
        }
        return 1;
    }

    public static boolean requiresApproval(String previousLevel, String proposedLevel)
    {
        if ("STRATEGIC".equals(proposedLevel))
        {
            return true;
        }
        if (previousLevel == null)
        {
            return false;
        }
        return levelRank(proposedLevel) < levelRank(previousLevel);
    }

    public static String requireLevel(String value, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value),
                ScmSupplierConstants.MANAGEMENT_LEVELS, label);
    }
}
