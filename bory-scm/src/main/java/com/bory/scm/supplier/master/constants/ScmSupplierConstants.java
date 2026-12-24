package com.bory.scm.supplier.master.constants;

import java.util.Set;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.StringUtils;

/**
 * SCM G01 供应商基础域常量与领域值校验。
 */
public final class ScmSupplierConstants
{
    private ScmSupplierConstants()
    {
    }

    public static final String CATEGORY_DIMENSION_SUBJECT_NATURE = "SUBJECT_NATURE";
    public static final String CATEGORY_DIMENSION_BUSINESS_SCOPE = "BUSINESS_SCOPE";
    public static final Set<String> CATEGORY_DIMENSIONS = Set.of(
            CATEGORY_DIMENSION_SUBJECT_NATURE, CATEGORY_DIMENSION_BUSINESS_SCOPE);

    public static final String CATEGORY_STATUS_ACTIVE = "ACTIVE";
    public static final String CATEGORY_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> CATEGORY_STATUSES = Set.of(CATEGORY_STATUS_ACTIVE, CATEGORY_STATUS_INACTIVE);

    public static final String ADMISSION_DRAFT = "DRAFT";
    public static final String ADMISSION_APPROVED = "APPROVED";
    public static final Set<String> ADMISSION_STATUSES = Set.of(
            "DRAFT", "SUBMITTED", "UNDER_REVIEW", "RETURNED", "APPROVED",
            "REJECTED", "WITHDRAWN", "CANCELLED");

    public static final String COOPERATION_NOT_STARTED = "NOT_STARTED";
    public static final String COOPERATION_ACTIVE = "ACTIVE";
    public static final String COOPERATION_SUSPENDED = "SUSPENDED";
    public static final String COOPERATION_TERMINATED = "TERMINATED";
    public static final Set<String> COOPERATION_STATUSES = Set.of(
            COOPERATION_NOT_STARTED, COOPERATION_ACTIVE, COOPERATION_SUSPENDED, COOPERATION_TERMINATED);

    public static final String RISK_LOW = "LOW";
    public static final Set<String> RISK_LEVELS = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    public static final String MANAGEMENT_NORMAL = "NORMAL";
    public static final Set<String> MANAGEMENT_LEVELS = Set.of("STRATEGIC", "KEY", "NORMAL");

    public static final String CONTACT_TYPE_STATUS_ACTIVE = "ACTIVE";
    public static final String CONTACT_TYPE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> CONTACT_TYPE_STATUSES = Set.of(
            CONTACT_TYPE_STATUS_ACTIVE, CONTACT_TYPE_STATUS_INACTIVE);

    public static final int FLAG_NO = 0;
    public static final int FLAG_YES = 1;

    public static String requireOneOf(String value, Set<String> allowed, String label)
    {
        if (value == null || !allowed.contains(value))
        {
            throw new ServiceException(label + "取值不合法：" + value);
        }
        return value;
    }

    public static String optionalOneOf(String value, Set<String> allowed, String label)
    {
        if (StringUtils.isBlank(value))
        {
            return null;
        }
        return requireOneOf(value, allowed, label);
    }

    public static String upperOrNull(String value)
    {
        return StringUtils.isBlank(value) ? null : value.trim().toUpperCase();
    }

    public static String trimToNull(String value)
    {
        return StringUtils.isBlank(value) ? null : value.trim();
    }

    public static int requireFlag(Integer value, String label, int defaultValue)
    {
        if (value == null)
        {
            return defaultValue;
        }
        if (value != FLAG_NO && value != FLAG_YES)
        {
            throw new ServiceException(label + "只能是0或1");
        }
        return value;
    }
}
