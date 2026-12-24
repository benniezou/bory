package com.bory.gad.common.support;

import com.bory.common.exception.ServiceException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 出参格式化：ID/金额/时间统一按字符串出，避免 JS 精度与二次舍入问题。 */
public final class ValueFormats {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ValueFormats() {
    }

    public static String id(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    public static String decimal(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    public static String dateTime(LocalDateTime value) {
        return value == null ? null : DATE_TIME.format(value);
    }

    public static Long requireId(Long value, String fieldName) {
        if (value == null || value <= 0L) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return value;
    }

    public static Long parseId(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(fieldName + "不能为空");
        }
        try {
            return requireId(Long.valueOf(value.trim()), fieldName);
        } catch (NumberFormatException ex) {
            throw new ServiceException(fieldName + "格式不正确");
        }
    }

    public static String requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw new ServiceException(fieldName + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    public static String trimToNull(String value, int maxLength, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        return trimmed;
    }

    public static BigDecimal requirePositive(BigDecimal value, String fieldName) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException(fieldName + "必须大于 0");
        }
        return value;
    }

    public static BigDecimal requireNotNegative(BigDecimal value, String fieldName) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(fieldName + "不能为负数");
        }
        return value;
    }

    public static int nextVersion(Integer current) {
        return current == null ? 1 : current + 1;
    }
}
