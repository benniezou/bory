package com.bory.scm.supplier.supply.constants;

import java.util.List;
import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.scm.supplier.master.constants.ScmSupplierConstants;

/**
 * SCM G08 供应商物料及供货资格领域常量与状态机约束。
 */
public final class ScmSupplierSupplyConstants
{
    public static final String MATERIAL_STATUS_PENDING = "PENDING";
    public static final String MATERIAL_STATUS_ACTIVE = "ACTIVE";
    public static final String MATERIAL_STATUS_SUSPENDED = "SUSPENDED";
    public static final String MATERIAL_STATUS_TERMINATED = "TERMINATED";
    public static final Set<String> COOPERATION_TYPES = Set.of("SUPPLY", "OUTSOURCING", "AGENT", "OTHER");
    public static final Set<String> MATERIAL_STATUSES = Set.of(MATERIAL_STATUS_PENDING,
            MATERIAL_STATUS_ACTIVE, MATERIAL_STATUS_SUSPENDED, MATERIAL_STATUS_TERMINATED);

    public static final String QUALIFICATION_STATUS_DRAFT = "DRAFT";
    public static final String QUALIFICATION_STATUS_PENDING_REVIEW = "PENDING_REVIEW";
    public static final String QUALIFICATION_STATUS_APPROVED = "APPROVED";
    public static final String QUALIFICATION_STATUS_SUSPENDED = "SUSPENDED";
    public static final String QUALIFICATION_STATUS_EXPIRED = "EXPIRED";
    public static final String QUALIFICATION_STATUS_REJECTED = "REJECTED";
    public static final String QUALIFICATION_STATUS_WITHDRAWN = "WITHDRAWN";
    public static final String QUALIFICATION_STATUS_TERMINATED = "TERMINATED";
    public static final Set<String> QUALIFICATION_STATUSES = Set.of(QUALIFICATION_STATUS_DRAFT,
            QUALIFICATION_STATUS_PENDING_REVIEW, QUALIFICATION_STATUS_APPROVED,
            QUALIFICATION_STATUS_SUSPENDED, QUALIFICATION_STATUS_EXPIRED,
            QUALIFICATION_STATUS_REJECTED, QUALIFICATION_STATUS_WITHDRAWN,
            QUALIFICATION_STATUS_TERMINATED);

    public static final String RECEIVE_SCOPE_ALL = "ALL";
    public static final String RECEIVE_SCOPE_SPECIFIED = "SPECIFIED";
    public static final Set<String> RECEIVE_SCOPE_TYPES = Set.of(RECEIVE_SCOPE_ALL, RECEIVE_SCOPE_SPECIFIED);

    public static final String SHIPPING_STATUS_ACTIVE = "ACTIVE";
    public static final String SHIPPING_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> SHIPPING_STATUSES = Set.of(SHIPPING_STATUS_ACTIVE,
            SHIPPING_STATUS_INACTIVE);

    public static final String APPLY_TYPE_NEW = "NEW";
    public static final String APPLY_TYPE_CHANGE = "CHANGE";
    public static final String APPLY_TYPE_RENEW = "RENEW";
    public static final String APPLY_TYPE_RESTORE = "RESTORE";
    public static final Set<String> APPLY_TYPES = Set.of(APPLY_TYPE_NEW, APPLY_TYPE_CHANGE,
            APPLY_TYPE_RENEW, APPLY_TYPE_RESTORE);

    public static final String APPLY_STATUS_DRAFT = "DRAFT";
    public static final String APPLY_STATUS_SUBMITTED = "SUBMITTED";
    public static final String APPLY_STATUS_UNDER_REVIEW = "UNDER_REVIEW";
    public static final String APPLY_STATUS_RETURNED = "RETURNED";
    public static final String APPLY_STATUS_APPROVED = "APPROVED";
    public static final String APPLY_STATUS_REJECTED = "REJECTED";
    public static final String APPLY_STATUS_CANCELLED = "CANCELLED";
    public static final String APPLY_STATUS_APPLIED = "APPLIED";
    public static final Set<String> APPLY_STATUSES = Set.of(APPLY_STATUS_DRAFT, APPLY_STATUS_SUBMITTED,
            APPLY_STATUS_UNDER_REVIEW, APPLY_STATUS_RETURNED, APPLY_STATUS_APPROVED,
            APPLY_STATUS_REJECTED, APPLY_STATUS_CANCELLED, APPLY_STATUS_APPLIED);

    public static final String REVIEW_STATUS_DRAFT = "DRAFT";
    public static final String REVIEW_STATUS_SUBMITTED = "SUBMITTED";
    public static final String REVIEW_STATUS_UNDER_REVIEW = "UNDER_REVIEW";
    public static final String REVIEW_STATUS_APPROVED = "APPROVED";
    public static final String REVIEW_STATUS_REJECTED = "REJECTED";
    public static final String REVIEW_STATUS_RETURNED = "RETURNED";
    public static final Set<String> REVIEW_STATUSES = Set.of(REVIEW_STATUS_DRAFT,
            REVIEW_STATUS_SUBMITTED, REVIEW_STATUS_UNDER_REVIEW, REVIEW_STATUS_APPROVED,
            REVIEW_STATUS_REJECTED, REVIEW_STATUS_RETURNED);

    public static final String VERSION_STATUS_PENDING = "PENDING";
    public static final String VERSION_STATUS_ACTIVE = "ACTIVE";
    public static final String VERSION_STATUS_SUPERSEDED = "SUPERSEDED";
    public static final String VERSION_STATUS_EXPIRED = "EXPIRED";
    public static final String VERSION_STATUS_REVOKED = "REVOKED";
    public static final Set<String> VERSION_STATUSES = Set.of(VERSION_STATUS_PENDING,
            VERSION_STATUS_ACTIVE, VERSION_STATUS_SUPERSEDED, VERSION_STATUS_EXPIRED,
            VERSION_STATUS_REVOKED);

    public static final Set<String> REVIEW_RESULTS = Set.of(REVIEW_STATUS_APPROVED,
            REVIEW_STATUS_REJECTED, REVIEW_STATUS_RETURNED);

    public static final String NUMBER_RULE_MATERIAL = "SCM_SUPPLIER_MATERIAL";
    public static final String NUMBER_RULE_APPLY = "SCM_SUPPLIER_SUPPLY_APPLY";
    public static final String NUMBER_RULE_QUALIFICATION = "SCM_SUPPLIER_SUPPLY_QUALIFICATION";
    public static final int SNAPSHOT_SCHEMA_VERSION = 1;
    public static final int MAX_SCOPE_KEY_LENGTH = 128;

    private ScmSupplierSupplyConstants()
    {
    }

    public static void validateMaterialTransition(String fromStatus, String toStatus)
    {
        boolean allowed = switch (fromStatus)
        {
            case MATERIAL_STATUS_PENDING -> MATERIAL_STATUS_PENDING.equals(toStatus)
                    || MATERIAL_STATUS_ACTIVE.equals(toStatus)
                    || MATERIAL_STATUS_TERMINATED.equals(toStatus);
            case MATERIAL_STATUS_ACTIVE -> MATERIAL_STATUS_ACTIVE.equals(toStatus)
                    || MATERIAL_STATUS_SUSPENDED.equals(toStatus)
                    || MATERIAL_STATUS_TERMINATED.equals(toStatus);
            case MATERIAL_STATUS_SUSPENDED -> MATERIAL_STATUS_SUSPENDED.equals(toStatus)
                    || MATERIAL_STATUS_ACTIVE.equals(toStatus)
                    || MATERIAL_STATUS_TERMINATED.equals(toStatus);
            case MATERIAL_STATUS_TERMINATED -> MATERIAL_STATUS_TERMINATED.equals(toStatus);
            default -> false;
        };
        if (!allowed)
        {
            if (MATERIAL_STATUS_TERMINATED.equals(fromStatus)
                    && MATERIAL_STATUS_ACTIVE.equals(toStatus))
            {
                throw new ServiceException("已终止的供应商物料合作关系不允许恢复");
            }
            throw new ServiceException("供应商物料合作关系状态不允许从 " + fromStatus + " 变更为 " + toStatus);
        }
    }

    public static String requireMaterialStatus(String value)
    {
        String normalized = ScmSupplierConstants.requireOneOf(value, MATERIAL_STATUSES, "供应商物料合作状态");
        return normalized;
    }

    public static String requireReceiveScopeType(String value)
    {
        return ScmSupplierConstants.requireOneOf(value, RECEIVE_SCOPE_TYPES, "接收范围类型");
    }

    public static String requireApplyType(String value)
    {
        return ScmSupplierConstants.requireOneOf(value, APPLY_TYPES, "申请类型");
    }

    public static String requireCooperationType(String value)
    {
        return ScmSupplierConstants.requireOneOf(value, COOPERATION_TYPES, "合作类型");
    }

    public static String normalizeScopeKey(String receiveScopeType, List<Long> receiveLocationIds)
    {
        String scopeType = requireReceiveScopeType(receiveScopeType);
        if (RECEIVE_SCOPE_ALL.equals(scopeType))
        {
            return "ALL";
        }
        if (receiveLocationIds == null || receiveLocationIds.isEmpty())
        {
            throw new ServiceException("指定接收范围至少需要一个有效接收地点");
        }
        String key = "LOC:" + String.join(",", receiveLocationIds.stream().distinct().sorted()
                .map(String::valueOf).toList());
        if (key.length() > MAX_SCOPE_KEY_LENGTH)
        {
            throw new ServiceException("供货范围键过长，接收地点数量过多");
        }
        return key;
    }
}
