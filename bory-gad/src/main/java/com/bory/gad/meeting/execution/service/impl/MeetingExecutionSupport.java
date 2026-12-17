package com.bory.gad.meeting.execution.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.execution.constants.MeetingExecutionConstants;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * GAD-04 批次5D（会议服务申请/服务执行/执行日志/现场异常）公共支撑：
 * 枚举归一、文本与金额校验、时间指纹、编号防手工等无状态工具。
 */
final class MeetingExecutionSupport {

    private MeetingExecutionSupport() {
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

    static String defaultIfBlank(String value, String fallback, int maxLength) {
        return truncate(firstNonBlank(value, fallback), maxLength);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static Long requireId(Long value, String label) {
        if (value == null || value <= 0L) {
            throw new ServiceException(label + "不能为空");
        }
        return value;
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

    static Integer requirePositive(Integer value, String label) {
        if (value == null || value <= 0) {
            throw new ServiceException(label + "必须大于 0");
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

    static BigDecimal optionalNotNegative(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        return ValueFormats.requireNotNegative(value, label);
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

    // ------------------------------------------------------------ 文本/原因

    static String textOrNull(String value, int maxLength, String fieldName) {
        return ValueFormats.trimToNull(value, maxLength, fieldName);
    }

    static String requireText(String value, String fieldName, int maxLength) {
        return ValueFormats.requireText(value, fieldName, maxLength);
    }

    static String requireReason(String raw, String label) {
        String value = trimToNull(raw);
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (value.length() > MeetingExecutionConstants.REASON_MAX_LEN) {
            throw new ServiceException(label + "超长，最多 " + MeetingExecutionConstants.REASON_MAX_LEN + " 字符");
        }
        return value;
    }

    // ------------------------------------------------------------ 编号

    static void rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统自动生成，不允许手工指定");
        }
    }

    // ------------------------------------------------------------ 时间

    static String fp(LocalDateTime value) {
        return value == null ? null : value.toString();
    }
}
