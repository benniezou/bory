package com.bory.scm.supplier.order.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierOrderConstants
{
    private ScmSupplierOrderConstants()
    {
    }

    public static final String NUMBER_RULE_ORDER = "SCM_SUPPLIER_ORDER";
    public static final String NUMBER_RULE_CONFIRMATION = "SCM_SUPPLIER_ORDER_CONFIRMATION";
    public static final String SOURCE_SYSTEM_PUR = "PUR";

    public static final String COLLAB_PENDING = "PENDING_CONFIRMATION";
    public static final String COLLAB_CONFIRMED = "CONFIRMED";
    public static final String COLLAB_PARTIAL = "PARTIAL_CONFIRMED";
    public static final String COLLAB_CHANGE_REQUESTED = "CHANGE_REQUESTED";
    public static final String COLLAB_REJECTED = "REJECTED";
    public static final String COLLAB_CANCELLED = "CANCELLED";
    public static final String COLLAB_CLOSED = "CLOSED";
    public static final Set<String> COLLABORATION_STATUSES = Set.of(COLLAB_PENDING, COLLAB_CONFIRMED,
            COLLAB_PARTIAL, COLLAB_CHANGE_REQUESTED, COLLAB_REJECTED, COLLAB_CANCELLED, COLLAB_CLOSED);

    public static final String CONFIRMATION_SUBMITTED = "SUBMITTED";
    public static final String CONFIRMATION_ACCEPTED = "ACCEPTED";
    public static final String CONFIRMATION_REJECTED = "REJECTED";
    public static final Set<String> CONFIRMATION_STATUSES = Set.of(CONFIRMATION_SUBMITTED,
            CONFIRMATION_ACCEPTED, CONFIRMATION_REJECTED);

    public static final Set<String> CONFIRMATION_TYPES = Set.of("FULL", "PARTIAL", "REJECT",
            "CHANGE_REQUEST");
    public static final Set<String> LINE_CONFIRMATION_STATUSES = Set.of("CONFIRMED", "PARTIAL",
            "REJECTED", "CHANGE_REQUESTED");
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
