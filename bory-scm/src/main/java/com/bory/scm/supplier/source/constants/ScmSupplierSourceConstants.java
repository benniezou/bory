package com.bory.scm.supplier.source.constants;

import java.util.Map;
import java.util.Set;

/**
 * SCM G03 生产来源域常量与状态机规则。
 */
public final class ScmSupplierSourceConstants
{
    private ScmSupplierSourceConstants()
    {
    }

    public static final String SOURCE_TYPE_SUPPLIER_SELF = "SUPPLIER_SELF";
    public static final String SOURCE_TYPE_THIRD_PARTY_MANUFACTURER = "THIRD_PARTY_MANUFACTURER";
    public static final String SOURCE_TYPE_AUTHORIZED_MANUFACTURER = "AUTHORIZED_MANUFACTURER";
    public static final String SOURCE_TYPE_OTHER = "OTHER";
    public static final Set<String> SOURCE_TYPES = Set.of(
            SOURCE_TYPE_SUPPLIER_SELF, SOURCE_TYPE_THIRD_PARTY_MANUFACTURER,
            SOURCE_TYPE_AUTHORIZED_MANUFACTURER, SOURCE_TYPE_OTHER);

    public static final String VERIFICATION_UNVERIFIED = "UNVERIFIED";
    public static final String VERIFICATION_PENDING = "PENDING";
    public static final String VERIFICATION_VERIFIED = "VERIFIED";
    public static final String VERIFICATION_REJECTED = "REJECTED";
    public static final Set<String> VERIFICATION_STATUSES = Set.of(
            VERIFICATION_UNVERIFIED, VERIFICATION_PENDING, VERIFICATION_VERIFIED, VERIFICATION_REJECTED);

    public static final String COOPERATION_PENDING = "PENDING";
    public static final String COOPERATION_ACTIVE = "ACTIVE";
    public static final String COOPERATION_SUSPENDED = "SUSPENDED";
    public static final String COOPERATION_TERMINATED = "TERMINATED";
    public static final Set<String> COOPERATION_STATUSES = Set.of(
            COOPERATION_PENDING, COOPERATION_ACTIVE, COOPERATION_SUSPENDED, COOPERATION_TERMINATED);
    public static final Set<String> SOURCE_CREATE_COOPERATION_STATUSES = Set.of(
            COOPERATION_PENDING, COOPERATION_ACTIVE);

    public static final String RELATIONSHIP_SELF_MANUFACTURING = "SELF_MANUFACTURING";
    public static final String RELATIONSHIP_AUTHORIZED_DISTRIBUTION = "AUTHORIZED_DISTRIBUTION";
    public static final String RELATIONSHIP_CONTRACT_MANUFACTURING = "CONTRACT_MANUFACTURING";
    public static final String RELATIONSHIP_PROCUREMENT_SOURCE = "PROCUREMENT_SOURCE";
    public static final String RELATIONSHIP_OTHER = "OTHER";
    public static final Set<String> RELATIONSHIP_TYPES = Set.of(
            RELATIONSHIP_SELF_MANUFACTURING, RELATIONSHIP_AUTHORIZED_DISTRIBUTION,
            RELATIONSHIP_CONTRACT_MANUFACTURING, RELATIONSHIP_PROCUREMENT_SOURCE, RELATIONSHIP_OTHER);

    public static final String RELATIONSHIP_PENDING = "PENDING";
    public static final String RELATIONSHIP_ACTIVE = "ACTIVE";
    public static final String RELATIONSHIP_SUSPENDED = "SUSPENDED";
    public static final String RELATIONSHIP_TERMINATED = "TERMINATED";
    public static final String RELATIONSHIP_EXPIRED = "EXPIRED";
    public static final Set<String> RELATIONSHIP_STATUSES = Set.of(
            RELATIONSHIP_PENDING, RELATIONSHIP_ACTIVE, RELATIONSHIP_SUSPENDED,
            RELATIONSHIP_TERMINATED, RELATIONSHIP_EXPIRED);
    public static final Set<String> RELATIONSHIP_CREATE_STATUSES = Set.of(
            RELATIONSHIP_PENDING, RELATIONSHIP_ACTIVE);
    public static final Set<String> RELATIONSHIP_TERMINAL_STATUSES = Set.of(
            RELATIONSHIP_TERMINATED, RELATIONSHIP_EXPIRED);

    public static final String SITE_DRAFT = "DRAFT";
    public static final String SITE_PENDING_REVIEW = "PENDING_REVIEW";
    public static final String SITE_ACTIVE = "ACTIVE";
    public static final String SITE_SUSPENDED = "SUSPENDED";
    public static final String SITE_CLOSED = "CLOSED";
    public static final Set<String> SITE_STATUSES = Set.of(
            SITE_DRAFT, SITE_PENDING_REVIEW, SITE_ACTIVE, SITE_SUSPENDED, SITE_CLOSED);
    public static final Set<String> SITE_CREATE_STATUSES = Set.of(
            SITE_DRAFT, SITE_PENDING_REVIEW, SITE_ACTIVE);

    private static final Map<String, Set<String>> VERIFICATION_TRANSITIONS = Map.of(
            VERIFICATION_UNVERIFIED, Set.of(VERIFICATION_UNVERIFIED, VERIFICATION_PENDING,
                    VERIFICATION_VERIFIED, VERIFICATION_REJECTED),
            VERIFICATION_PENDING, Set.of(VERIFICATION_PENDING, VERIFICATION_UNVERIFIED,
                    VERIFICATION_VERIFIED, VERIFICATION_REJECTED),
            VERIFICATION_VERIFIED, Set.of(VERIFICATION_VERIFIED, VERIFICATION_PENDING,
                    VERIFICATION_REJECTED),
            VERIFICATION_REJECTED, Set.of(VERIFICATION_REJECTED, VERIFICATION_PENDING,
                    VERIFICATION_UNVERIFIED));

    private static final Map<String, Set<String>> COOPERATION_TRANSITIONS = Map.of(
            COOPERATION_PENDING, Set.of(COOPERATION_PENDING, COOPERATION_ACTIVE, COOPERATION_TERMINATED),
            COOPERATION_ACTIVE, Set.of(COOPERATION_ACTIVE, COOPERATION_SUSPENDED, COOPERATION_TERMINATED),
            COOPERATION_SUSPENDED, Set.of(COOPERATION_SUSPENDED, COOPERATION_ACTIVE, COOPERATION_TERMINATED),
            COOPERATION_TERMINATED, Set.of(COOPERATION_TERMINATED));

    private static final Map<String, Set<String>> RELATIONSHIP_TRANSITIONS = Map.of(
            RELATIONSHIP_PENDING, Set.of(RELATIONSHIP_PENDING, RELATIONSHIP_ACTIVE, RELATIONSHIP_TERMINATED),
            RELATIONSHIP_ACTIVE, Set.of(RELATIONSHIP_ACTIVE, RELATIONSHIP_SUSPENDED,
                    RELATIONSHIP_TERMINATED, RELATIONSHIP_EXPIRED),
            RELATIONSHIP_SUSPENDED, Set.of(RELATIONSHIP_SUSPENDED, RELATIONSHIP_ACTIVE,
                    RELATIONSHIP_TERMINATED, RELATIONSHIP_EXPIRED),
            RELATIONSHIP_TERMINATED, Set.of(RELATIONSHIP_TERMINATED),
            RELATIONSHIP_EXPIRED, Set.of(RELATIONSHIP_EXPIRED));

    private static final Map<String, Set<String>> SITE_TRANSITIONS = Map.of(
            SITE_DRAFT, Set.of(SITE_DRAFT, SITE_PENDING_REVIEW, SITE_ACTIVE, SITE_CLOSED),
            SITE_PENDING_REVIEW, Set.of(SITE_PENDING_REVIEW, SITE_DRAFT, SITE_ACTIVE, SITE_CLOSED),
            SITE_ACTIVE, Set.of(SITE_ACTIVE, SITE_SUSPENDED, SITE_CLOSED),
            SITE_SUSPENDED, Set.of(SITE_SUSPENDED, SITE_ACTIVE, SITE_CLOSED),
            SITE_CLOSED, Set.of(SITE_CLOSED));

    public static boolean canTransitionVerification(String from, String to)
    {
        return canTransition(VERIFICATION_TRANSITIONS, from, to);
    }

    public static boolean canTransitionCooperation(String from, String to)
    {
        return canTransition(COOPERATION_TRANSITIONS, from, to);
    }

    public static boolean canTransitionRelationship(String from, String to)
    {
        return canTransition(RELATIONSHIP_TRANSITIONS, from, to);
    }

    public static boolean canTransitionSite(String from, String to)
    {
        return canTransition(SITE_TRANSITIONS, from, to);
    }

    private static boolean canTransition(Map<String, Set<String>> transitions, String from, String to)
    {
        if (from == null || to == null)
        {
            return false;
        }
        Set<String> targets = transitions.get(from);
        return targets != null && targets.contains(to);
    }
}
