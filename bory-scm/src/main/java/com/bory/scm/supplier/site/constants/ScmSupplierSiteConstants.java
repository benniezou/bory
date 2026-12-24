package com.bory.scm.supplier.site.constants;

import java.util.Map;
import java.util.Set;

/**
 * SCM G02 供应商地点域常量与状态机规则。
 */
public final class ScmSupplierSiteConstants
{
    private ScmSupplierSiteConstants()
    {
    }

    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_PENDING_REVIEW = "PENDING_REVIEW";
    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_CLOSED = "CLOSED";
    public static final Set<String> STATUSES = Set.of(
            STATUS_DRAFT, STATUS_PENDING_REVIEW, STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_CLOSED);
    public static final Set<String> CREATE_STATUSES = Set.of(STATUS_DRAFT, STATUS_PENDING_REVIEW, STATUS_ACTIVE);

    public static final String USAGE_OFFICE = "OFFICE";
    public static final String USAGE_PRODUCTION = "PRODUCTION";
    public static final String USAGE_WAREHOUSE = "WAREHOUSE";
    public static final String USAGE_SHIPPING = "SHIPPING";
    public static final String USAGE_SERVICE = "SERVICE";
    public static final String USAGE_OTHER = "OTHER";
    public static final Set<String> USAGE_CODES = Set.of(
            USAGE_OFFICE, USAGE_PRODUCTION, USAGE_WAREHOUSE, USAGE_SHIPPING, USAGE_SERVICE, USAGE_OTHER);

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            STATUS_DRAFT, Set.of(STATUS_DRAFT, STATUS_PENDING_REVIEW, STATUS_ACTIVE, STATUS_CLOSED),
            STATUS_PENDING_REVIEW, Set.of(STATUS_PENDING_REVIEW, STATUS_DRAFT, STATUS_ACTIVE, STATUS_CLOSED),
            STATUS_ACTIVE, Set.of(STATUS_ACTIVE, STATUS_SUSPENDED, STATUS_CLOSED),
            STATUS_SUSPENDED, Set.of(STATUS_SUSPENDED, STATUS_ACTIVE, STATUS_CLOSED),
            STATUS_CLOSED, Set.of(STATUS_CLOSED));

    public static boolean canTransition(String from, String to)
    {
        if (from == null || to == null)
        {
            return false;
        }
        Set<String> targets = TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }
}
