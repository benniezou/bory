package com.bory.gad.meeting.core.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.core.constants.MeetingCoreConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * GAD-04 批次5C（会议基础信息/会议室关联/参会人员/通知/参会历史）公共支撑：
 * 枚举归一、时间与 JSON 校验、编号防手工、快照 JSON 序列化。
 */
final class MeetingCoreSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private MeetingCoreSupport() {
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

    /** 0/1 标记归一：空取默认值，非 0/1 拒绝。 */
    static Integer normalizeFlag(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(label + "只能为 0 或 1");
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

    static String fp(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    // ------------------------------------------------------------ 编号

    static void rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统自动生成，不允许手工指定");
        }
    }

    // ------------------------------------------------------------ JSON（Jackson 3）

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    static String normalizeJsonOrNull(String value, String fieldName, int maxLength) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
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

    // ------------------------------------------------------------ 版本

    static int nextVersion(Integer current) {
        return current == null ? 1 : current + 1;
    }

    static String textOrNull(String value, int maxLength, String fieldName) {
        return ValueFormats.trimToNull(value, maxLength, fieldName);
    }

    static String requireText(String value, String fieldName, int maxLength) {
        return ValueFormats.requireText(value, fieldName, maxLength);
    }

    static String defaultIfBlank(String value, String fallback, int maxLength) {
        return truncate(firstNonBlank(value, fallback), maxLength);
    }

    static String requireReason(String raw, String label) {
        String value = trimToNull(raw);
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (value.length() > MeetingCoreConstants.REASON_MAX_LEN) {
            throw new ServiceException(label + "超长，最多 " + MeetingCoreConstants.REASON_MAX_LEN + " 字符");
        }
        return value;
    }
}
