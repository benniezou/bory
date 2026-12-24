package com.bory.scm.supplier.allocation.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierAllocationConstants
{
    private ScmSupplierAllocationConstants()
    {
    }

    public static final String NUMBER_RULE_POLICY = "SCM_SUPPLIER_PURCHASE_ALLOCATION_POLICY";

    public static final String POLICY_DRAFT = "DRAFT";
    public static final String POLICY_ACTIVE = "ACTIVE";
    public static final String POLICY_DISABLED = "DISABLED";
    public static final Set<String> POLICY_STATUSES = Set.of(POLICY_DRAFT, POLICY_ACTIVE, POLICY_DISABLED);

    public static final String VERSION_DRAFT = "DRAFT";
    public static final String VERSION_ACTIVE = "ACTIVE";
    public static final String VERSION_SUPERSEDED = "SUPERSEDED";
    public static final String VERSION_EXPIRED = "EXPIRED";
    public static final Set<String> VERSION_STATUSES = Set.of(VERSION_DRAFT, VERSION_ACTIVE,
            VERSION_SUPERSEDED, VERSION_EXPIRED);

    public static final String ITEM_DRAFT = "DRAFT";
    public static final String ITEM_ACTIVE = "ACTIVE";
    public static final String ITEM_INACTIVE = "INACTIVE";
    public static final Set<String> ITEM_STATUSES = Set.of(ITEM_DRAFT, ITEM_ACTIVE, ITEM_INACTIVE);

    public static final String METHOD_PERCENTAGE = "PERCENTAGE";
    public static final String METHOD_QUANTITY = "QUANTITY";
    public static final String METHOD_AMOUNT = "AMOUNT";
    public static final Set<String> ALLOCATION_METHODS = Set.of(METHOD_PERCENTAGE, METHOD_QUANTITY,
            METHOD_AMOUNT);

    public static final Set<String> ALLOCATION_SCOPES = Set.of("ALL", "SUPPLIER", "MATERIAL",
            "MATERIAL_CATEGORY", "SUPPLIER_MATERIAL", "SOURCE_SITE", "RECEIVE_LOCATION",
            "BUSINESS_TYPE");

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
