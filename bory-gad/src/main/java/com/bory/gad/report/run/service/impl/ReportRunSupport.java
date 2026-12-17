package com.bory.gad.report.run.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.run.constants.ReportRunConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * GAD-11 批次9B 运行/订阅域公共支撑：枚举归一、JSON 校验、时区/Cron/币种校验、分页与默认值收口。
 */
public final class ReportRunSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private static final Pattern CRON_FIELD_PATTERN = Pattern.compile("^[0-9A-Za-z*?,/#\\-LW]+$");

    private ReportRunSupport() {
    }

    // ------------------------------------------------------------ 基础

    public static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    public static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }

    public static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    public static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        if (StringUtils.hasText(second)) {
            return second.trim();
        }
        return null;
    }

    public static String dateTime(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }

    public static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    public static Long resolveCompany(Long pathCompanyId, Long bodyCompanyId) {
        if (pathCompanyId != null && pathCompanyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        if (bodyCompanyId != null && bodyCompanyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        if (pathCompanyId != null && bodyCompanyId != null
                && !pathCompanyId.equals(bodyCompanyId)) {
            throw new ServiceException("公司ID不一致");
        }
        return pathCompanyId != null ? pathCompanyId : bodyCompanyId;
    }

    public static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    public static String normalizeRequired(String value, Set<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    public static String normalizeOptionalOrNull(String value, Set<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return null;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    public static int flag(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(label + "只能为 0 或 1");
        }
        return value;
    }

    public static long pageNum(long value) {
        return value <= 0L ? 1L : value;
    }

    public static long pageSize(long value) {
        return value <= 0L ? 10L : Math.min(value, 200L);
    }

    public static long nonNegativeLong(Long value, long defaultValue, String label) {
        long resolved = value == null ? defaultValue : value;
        if (resolved < 0L) {
            throw new ServiceException(label + "不能为负数");
        }
        return resolved;
    }

    public static long requirePositiveLong(Long value, String label) {
        if (value == null || value <= 0L) {
            throw new ServiceException(label + "不能为空");
        }
        return value;
    }

    public static String reasonOrDefault(String reason, String defaultReason) {
        String trimmed = trimToNull(reason);
        if (trimmed == null) {
            return defaultReason;
        }
        if (trimmed.length() > ReportRunConstants.REASON_MAX_LEN) {
            throw new ServiceException("操作原因超长，最多 " + ReportRunConstants.REASON_MAX_LEN
                    + " 字符");
        }
        return trimmed;
    }

    public static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    // ------------------------------------------------------------ JSON

    public static String normalizeJsonOrNull(String value, int maxLength, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        try {
            JsonNode node = MAPPER.readTree(trimmed);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    public static String normalizeJsonRequired(String value, int maxLength, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return normalizeJsonOrNull(trimmed, maxLength, fieldName);
    }

    public static String normalizeJsonObjectOrArrayRequired(String value, int maxLength,
                                                            String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        if (trimmed.length() > maxLength) {
            throw new ServiceException(fieldName + "超长，最多 " + maxLength + " 字符");
        }
        try {
            JsonNode node = MAPPER.readTree(trimmed);
            if (node == null || node.isMissingNode() || node.isNull()
                    || (!node.isObject() && !node.isArray())) {
                throw new ServiceException(fieldName + "必须是 JSON 对象或数组");
            }
            if (node.isEmpty()) {
                throw new ServiceException(fieldName + "不能为空");
            }
            return trimmed;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    // ------------------------------------------------------------ 报表运行专用

    /** 基础币种：3 位大写字母代码。 */
    public static String requireCurrencyCode(String value) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException("基础币种不能为空");
        }
        if (!CURRENCY_PATTERN.matcher(normalized).matches()) {
            throw new ServiceException("基础币种必须为 3 位大写字母代码：" + normalized);
        }
        return normalized;
    }

    /** 时区：缺省 Asia/Shanghai，非空必须为合法 IANA 时区。 */
    public static String normalizeTimezone(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return ReportRunConstants.DEFAULT_TIMEZONE;
        }
        if (trimmed.length() > ReportRunConstants.TIMEZONE_MAX_LEN) {
            throw new ServiceException("时区编码超长，最多 " + ReportRunConstants.TIMEZONE_MAX_LEN
                    + " 字符");
        }
        try {
            ZoneId.of(trimmed);
        } catch (DateTimeException ex) {
            throw new ServiceException("时区编码不正确：" + trimmed);
        }
        return trimmed;
    }

    /** Cron 表达式：5 至 7 段空白分隔，字符集受控。 */
    public static String validateCronExpression(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException("Cron 表达式不能为空");
        }
        if (trimmed.length() > ReportRunConstants.EXPRESSION_MAX_LEN) {
            throw new ServiceException("Cron 表达式超长，最多 " + ReportRunConstants.EXPRESSION_MAX_LEN
                    + " 字符");
        }
        String[] fields = trimmed.split("\\s+");
        if (fields.length < 5 || fields.length > 7) {
            throw new ServiceException("Cron 表达式必须为 5 至 7 段（秒 分 时 日 月 周 年）");
        }
        for (String field : fields) {
            if (!CRON_FIELD_PATTERN.matcher(field).matches()) {
                throw new ServiceException("Cron 表达式包含非法字符：" + field);
            }
        }
        return trimmed;
    }

    /** 计划/订阅表达式：CRON 类型按 Cron 校验，其余类型若填仅做长度与空白收口。 */
    public static String normalizeExpression(String value, boolean cron) {
        if (cron) {
            return validateCronExpression(value);
        }
        String trimmed = trimToNull(value);
        if (trimmed != null && trimmed.length() > ReportRunConstants.EXPRESSION_MAX_LEN) {
            throw new ServiceException("调度表达式超长，最多 "
                    + ReportRunConstants.EXPRESSION_MAX_LEN + " 字符");
        }
        return trimmed;
    }
}
