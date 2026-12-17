package com.bory.gad.report.snapshot.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.snapshot.constants.ReportSnapshotConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * GAD-11 批次9C 快照/集团汇总域公共支撑：枚举归一、币种/汇率校验、JSON 校验、分页与默认值收口。
 */
public final class ReportSnapshotSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private ReportSnapshotSupport() {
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

    public static String dateTime(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }

    public static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    public static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    /** 解析可选公司（NULL 表示集团级）；显式传入必须为正数，路径与请求体同时存在时必须一致。 */
    public static Long resolveOptionalCompany(Long pathCompanyId, Long bodyCompanyId) {
        if (pathCompanyId != null && pathCompanyId <= 0L) {
            throw new ServiceException("公司ID格式不正确");
        }
        if (bodyCompanyId != null && bodyCompanyId <= 0L) {
            throw new ServiceException("公司ID格式不正确");
        }
        if (pathCompanyId != null && bodyCompanyId != null
                && !pathCompanyId.equals(bodyCompanyId)) {
            throw new ServiceException("公司ID不一致");
        }
        return pathCompanyId != null ? pathCompanyId : bodyCompanyId;
    }

    public static Long requireOptionalCompanyValid(Long companyId) {
        if (companyId != null && companyId <= 0L) {
            throw new ServiceException("公司ID格式不正确");
        }
        return companyId;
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

    public static long pageNum(Integer value) {
        if (value == null || value <= 0) {
            return 1L;
        }
        return value;
    }

    public static long pageSize(Integer value) {
        if (value == null || value <= 0) {
            return 10L;
        }
        return Math.min(value, 200L);
    }

    public static long nonNegativeLong(Long value, long defaultValue, String label) {
        long resolved = value == null ? defaultValue : value;
        if (resolved < 0L) {
            throw new ServiceException(label + "不能为负数");
        }
        return resolved;
    }

    public static int nonNegativeInt(Integer value, int defaultValue, String label) {
        int resolved = value == null ? defaultValue : value;
        if (resolved < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return resolved;
    }

    public static String reasonOrDefault(String reason, String defaultReason) {
        String trimmed = trimToNull(reason);
        if (trimmed == null) {
            return defaultReason;
        }
        if (trimmed.length() > ReportSnapshotConstants.REASON_MAX_LEN) {
            throw new ServiceException("操作原因超长，最多 " + ReportSnapshotConstants.REASON_MAX_LEN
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

    // ------------------------------------------------------------ 币种 / 汇率 / JSON

    public static String requireCurrencyCode(String value, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!CURRENCY_PATTERN.matcher(normalized).matches()) {
            throw new ServiceException(label + "必须为 3 位大写字母代码：" + normalized);
        }
        return normalized;
    }

    public static String normalizeCurrencyOrNull(String value, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return null;
        }
        if (!CURRENCY_PATTERN.matcher(normalized).matches()) {
            throw new ServiceException(label + "必须为 3 位大写字母代码：" + normalized);
        }
        return normalized;
    }

    /** 汇率非空时必须大于 0（财务汇率快照）。 */
    public static BigDecimal optionalExchangeRate(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        return ValueFormats.requirePositive(value, label);
    }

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
}
