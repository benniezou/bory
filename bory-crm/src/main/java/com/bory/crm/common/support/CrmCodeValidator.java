package com.bory.crm.common.support;

import java.util.Set;
import com.bory.common.exception.ServiceException;

/**
 * CRM 固定枚举白名单校验。
 */
public final class CrmCodeValidator
{
    private CrmCodeValidator()
    {
    }

    public static String requireAllowed(String value, Set<String> allowed, String label)
    {
        String normalized = trimToNull(value);
        if (normalized == null || !allowed.contains(normalized))
        {
            throw new ServiceException(label + "不合法");
        }
        return normalized;
    }

    public static String optionalAllowed(String value, Set<String> allowed, String label)
    {
        String normalized = trimToNull(value);
        if (normalized == null)
        {
            return null;
        }
        if (!allowed.contains(normalized))
        {
            throw new ServiceException(label + "不合法");
        }
        return normalized;
    }

    public static String trimToNull(String value)
    {
        if (value == null)
        {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String requireText(String value, String label)
    {
        String normalized = trimToNull(value);
        if (normalized == null)
        {
            throw new ServiceException(label + "不能为空");
        }
        return normalized;
    }
}
