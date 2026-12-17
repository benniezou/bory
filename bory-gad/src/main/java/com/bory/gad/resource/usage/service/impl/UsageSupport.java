package com.bory.gad.resource.usage.service.impl;

import com.bory.common.exception.ServiceException;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 办公资源使用（预约/借用/维护/检查/异常）公共支撑：枚举归一、原因抽取与指纹编码。
 */
final class UsageSupport {

    private UsageSupport() {
    }

    // ------------------------------------------------------------ 基础

    static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    static String firstNonBlank(String first, String second, String third) {
        String resolved = firstNonBlank(first, second);
        if (resolved != null) {
            return resolved;
        }
        return StringUtils.hasText(third) ? third.trim() : null;
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static String normalizeRequired(String value, List<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String normalizeOptional(String value, List<String> allowed, String label, String defaultValue) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return defaultValue;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    // ------------------------------------------------------------ 指纹编码

    static String listFingerprint(List<String> items) {
        if (items == null) {
            return "NULL";
        }
        StringBuilder builder = new StringBuilder();
        builder.append(items.size()).append('[');
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            String part = items.get(i);
            builder.append(part == null ? "" : part).append(';');
        }
        builder.append(']');
        return builder.toString();
    }
}
