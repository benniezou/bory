package com.bory.gad.meeting.booking.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.booking.constants.MeetingBookingConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 会议预约 / 会议申请 / 会议安排公共支撑：枚举归一、时间与 JSON 校验、编号防手工、快照 JSON 序列化。
 */
final class MeetingBookingSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private MeetingBookingSupport() {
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

    static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    static String dateTime(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }

    static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static Long optionalId(Long value, String label) {
        if (value == null) {
            return null;
        }
        if (value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
        return value;
    }

    static Long requireId(Long value, String label) {
        if (value == null || value <= 0L) {
            throw new ServiceException(label + "不能为空");
        }
        return value;
    }

    static Integer optionalPositive(Integer value, String label) {
        if (value == null) {
            return null;
        }
        if (value <= 0) {
            throw new ServiceException(label + "必须大于 0");
        }
        return value;
    }

    // ------------------------------------------------------------ 枚举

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

    // ------------------------------------------------------------ 时间

    static void requireTimeRange(LocalDateTime startAt, LocalDateTime endAt,
                                 String startLabel, String endLabel) {
        if (startAt == null) {
            throw new ServiceException(startLabel + "不能为空");
        }
        if (endAt == null) {
            throw new ServiceException(endLabel + "不能为空");
        }
        if (!startAt.isBefore(endAt)) {
            throw new ServiceException(startLabel + "必须早于" + endLabel);
        }
    }

    // ------------------------------------------------------------ 编号

    static void rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统自动生成，不允许手工指定");
        }
    }

    // ------------------------------------------------------------ JSON

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    static String normalizeJsonOrNull(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > MeetingBookingConstants.JSON_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + MeetingBookingConstants.JSON_MAX_LEN + " 字符");
        }
        try {
            var node = MAPPER.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    static String requireJson(String value, String fieldName) {
        String normalized = normalizeJsonOrNull(value, fieldName);
        if (normalized == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return normalized;
    }

    // ------------------------------------------------------------ 指纹片段

    static String fp(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    static Map<String, Object> orderedMap() {
        return new java.util.LinkedHashMap<>();
    }
}
