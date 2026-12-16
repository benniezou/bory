package com.bory.gad.visitor.support;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 访客域时间入参解析（与 GAD-02 同口径：yyyy-MM-dd / yyyy-MM-dd HH:mm:ss / ISO T 分隔）。
 */
public final class VisitorDateTimes {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private VisitorDateTimes() {
    }

    public static LocalDateTime parse(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        String text = value.trim();
        try {
            if (text.length() <= 10) {
                return LocalDate.parse(text).atStartOfDay();
            }
            String normalized = text.replace('T', ' ');
            if (normalized.length() == 16) {
                normalized = normalized + ":00";
            }
            if (normalized.length() > 19) {
                normalized = normalized.substring(0, 19);
            }
            return LocalDateTime.parse(normalized, DATE_TIME);
        } catch (RuntimeException ex) {
            throw new ServiceException(fieldName + "格式应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss");
        }
    }

    public static LocalDateTime require(String value, String fieldName) {
        LocalDateTime parsed = parse(value, fieldName);
        if (parsed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return parsed;
    }

    public static LocalDateTime orNow(String value, String fieldName) {
        LocalDateTime parsed = parse(value, fieldName);
        return parsed == null ? LocalDateTime.now() : parsed;
    }

    public static String format(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }
}
