package com.bory.scm.supplier.quality.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierQualityConstants
{
    private ScmSupplierQualityConstants()
    {
    }

    public static final String NUMBER_RULE_ISSUE = "SCM_SUPPLIER_QUALITY_ISSUE";
    public static final String NUMBER_RULE_RESPONSE = "SCM_SUPPLIER_QUALITY_RESPONSE";
    public static final String NUMBER_RULE_ACTION = "SCM_SUPPLIER_QUALITY_ACTION";

    public static final Set<String> ISSUE_STATUSES = Set.of("OPEN", "NOTIFIED", "IN_PROGRESS",
            "REWORK_REQUIRED", "RESPONSE_ACCEPTED", "CLOSED", "CANCELLED");
    public static final Set<String> RESPONSE_TYPES = Set.of("INITIAL", "SUPPLEMENT", "REWORK");
    public static final Set<String> RESPONSE_STATUSES = Set.of("SUBMITTED", "ACCEPTED", "REJECTED");
    public static final Set<String> ACTION_TYPES = Set.of("CORRECTIVE", "PREVENTIVE",
            "CONTAINMENT");
    public static final Set<String> ACTION_STATUSES = Set.of("OPEN", "IN_PROGRESS", "COMPLETED",
            "CANCELLED");
    public static final Set<String> RESPONSIBILITY_TYPES = Set.of("MANUFACTURER", "SUPPLIER",
            "LOGISTICS", "JOINT", "PENDING");
    public static final Set<String> RESPONSIBILITY_STATUSES = Set.of("PENDING", "CONFIRMED",
            "REJECTED");
    public static final Set<String> SUBMITTER_TYPES = Set.of("INTERNAL", "SUPPLIER", "SYSTEM");

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        return ScmSupplierConstants.requireOneOf(ScmSupplierConstants.upperOrNull(value), allowed, label);
    }

    public static void requireOperator(Long operatorId)
    {
        if (operatorId == null)
        {
            throw new ServiceException("操作人不能为空");
        }
    }
}
