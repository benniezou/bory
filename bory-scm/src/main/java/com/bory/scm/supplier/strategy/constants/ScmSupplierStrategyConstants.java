package com.bory.scm.supplier.strategy.constants;

import java.util.Map;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierStrategyConstants
{
    private ScmSupplierStrategyConstants()
    {
    }

    public static final String STRATEGY_DRAFT = "DRAFT";
    public static final String STRATEGY_ACTIVE = "ACTIVE";
    public static final String STRATEGY_DISABLED = "DISABLED";
    public static final Set<String> STRATEGY_STATUSES = Set.of(STRATEGY_DRAFT, STRATEGY_ACTIVE,
            STRATEGY_DISABLED);

    public static final String VERSION_DRAFT = "DRAFT";
    public static final String VERSION_ACTIVE = "ACTIVE";
    public static final String VERSION_SUPERSEDED = "SUPERSEDED";
    public static final String VERSION_EXPIRED = "EXPIRED";
    public static final Set<String> VERSION_STATUSES = Set.of(VERSION_DRAFT, VERSION_ACTIVE,
            VERSION_SUPERSEDED, VERSION_EXPIRED);

    public static final String TYPE_NORMAL = "NORMAL";
    public static final String TYPE_PREFERRED = "PREFERRED";
    public static final String TYPE_MONITORED = "MONITORED";
    public static final String TYPE_RESTRICTED = "RESTRICTED";
    public static final String TYPE_BLOCKED = "BLOCKED";
    public static final Set<String> STRATEGY_TYPES = Set.of(TYPE_NORMAL, TYPE_PREFERRED, TYPE_MONITORED,
            TYPE_RESTRICTED, TYPE_BLOCKED);

    public static final Set<String> SCOPE_TARGET_TYPES = Set.of("ALL", "SUPPLIER", "MATERIAL",
            "MATERIAL_CATEGORY", "SOURCE", "SOURCE_SITE", "RECEIVE_LOCATION", "BUSINESS_TYPE");
    public static final String SCOPE_INCLUDE = "INCLUDE";
    public static final String SCOPE_EXCLUDE = "EXCLUDE";
    public static final Set<String> SCOPE_MODES = Set.of(SCOPE_INCLUDE, SCOPE_EXCLUDE);

    public static final Map<String, Integer> SCOPE_SPECIFICITY = Map.of(
            "RECEIVE_LOCATION", 9, "SOURCE_SITE", 8, "SOURCE", 7, "MATERIAL", 6,
            "MATERIAL_CATEGORY", 5, "SUPPLIER", 4, "BUSINESS_TYPE", 3, "ALL", 1);

    public static final String NUMBER_RULE_STRATEGY = "SCM_SUPPLIER_PURCHASE_STRATEGY";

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
