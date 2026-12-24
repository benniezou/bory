package com.bory.scm.supplier.delivery.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

public final class ScmSupplierDeliveryConstants
{
    private ScmSupplierDeliveryConstants()
    {
    }

    public static final String NUMBER_RULE_PLAN = "SCM_SUPPLIER_DELIVERY_PLAN";
    public static final String NUMBER_RULE_APPOINTMENT = "SCM_SUPPLIER_DELIVERY_APPOINTMENT";
    public static final String NUMBER_RULE_RESERVATION = "SCM_DELIVERY_RESERVATION";
    public static final String NUMBER_RULE_ASN = "SCM_SUPPLIER_ASN";
    public static final String NUMBER_RULE_RECEIPT_FEEDBACK = "SCM_SUPPLIER_RECEIPT_FEEDBACK";
    public static final String NUMBER_RULE_RESOURCE = "SCM_DELIVERY_RESOURCE";
    public static final String NUMBER_RULE_CAPACITY = "SCM_DELIVERY_RESOURCE_CAPACITY";

    public static final Set<String> RESOURCE_TYPES = Set.of("DOCK", "GATE", "UNLOADING_AREA", "OTHER");
    public static final Set<String> RESOURCE_STATUSES = Set.of("ACTIVE", "INACTIVE");
    public static final Set<String> PLAN_STATUSES = Set.of("ACTIVE", "CLOSED", "CANCELLED");
    public static final Set<String> VERSION_SOURCES = Set.of("INTERNAL", "SUPPLIER", "SYSTEM");
    public static final Set<String> APPOINTMENT_STATUSES = Set.of("DRAFT", "SUBMITTED", "CONFIRMED",
            "REJECTED", "CANCELLED", "COMPLETED", "NO_SHOW");
    public static final Set<String> ASN_STATUSES = Set.of("DRAFT", "SUBMITTED", "CANCELLED", "CLOSED");
    public static final Set<String> RECEIPT_STATUSES = Set.of("RECEIVED", "PARTIAL", "REJECTED",
            "PROCESSED");
    public static final Set<String> RELATION_TYPES = Set.of("PRIMARY", "SPLIT", "SUPPLEMENT");
    public static final Set<String> SUBMITTER_TYPES = Set.of("INTERNAL", "SUPPLIER", "SYSTEM");
    public static final Set<String> RESERVATION_STATUSES = Set.of("ACTIVE", "RELEASED", "COMPLETED");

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
