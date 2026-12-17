package com.bory.gad.report.catalog.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.report.catalog.constants.ReportCatalogConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 报表目录公共支撑：枚举归一、JSON 校验、受控查询模板/表达式防 SQL 注入、标志位与版本校验。
 */
final class ReportCatalogSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Pattern SQL_TEMPLATE_PATTERN = Pattern.compile("^[A-Za-z0-9_.:-]+$");

    private static final Pattern GAD_DOMAIN_PATTERN = Pattern.compile("^GAD-(0[1-9]|1[01])$");

    private static final Pattern SQL_KEYWORD_PATTERN = Pattern.compile(
            "(?i)(?<![A-Za-z0-9_])(SELECT|INSERT|UPDATE|DELETE|DROP|ALTER|CREATE|TRUNCATE|UNION"
                    + "|EXEC|EXECUTE|GRANT|REVOKE|MERGE|REPLACE|CALL)(?![A-Za-z0-9_])");

    private static final Set<String> FORBIDDEN_TEMPLATE_KEYWORDS = Set.of(
            "SELECT", "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", "TRUNCATE", "UNION",
            "EXEC", "EXECUTE", "GRANT", "REVOKE", "MERGE", "REPLACE", "CALL", "DECLARE", "PRAGMA",
            "ATTACH", "DETACH", "UPSERT");

    static final int CODE_MAX_LEN = 64;
    static final int NAME_MAX_LEN = 128;
    static final int DOMAIN_MAX_LEN = 32;
    static final int PERMISSION_CODE_MAX_LEN = 128;
    static final int DESCRIPTION_MAX_LEN = 2000;
    static final int REMARK_MAX_LEN = 1000;
    static final int REASON_MAX_LEN = 1000;
    static final int MASK_RULE_MAX_LEN = 32;
    static final int SOURCE_FIELD_MAX_LEN = 128;
    static final int UNIT_NAME_MAX_LEN = 32;

    private ReportCatalogSupport() {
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

    static String dateTime(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static Long resolveCompany(Long pathCompanyId, Long bodyCompanyId) {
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

    static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    static String normalizeRequired(String value, Set<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String normalizeOptionalOrNull(String value, Set<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return null;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String normalizeScopeType(String value, Long companyId, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return companyId == null ? ReportCatalogConstants.SCOPE_GROUP
                    : ReportCatalogConstants.SCOPE_COMPANY;
        }
        if (!ReportCatalogConstants.SCOPE_TYPES.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static int flag(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(label + "只能为 0 或 1");
        }
        return value;
    }

    static int nonNegativeInt(Integer value, int defaultValue, String label) {
        int resolved = value == null ? defaultValue : value;
        if (resolved < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return resolved;
    }

    static int precisionScale(Integer value) {
        int resolved = value == null ? 2 : value;
        if (resolved < 0 || resolved > ReportCatalogConstants.MAX_PRECISION_SCALE) {
            throw new ServiceException("展示精度必须在 0 到 "
                    + ReportCatalogConstants.MAX_PRECISION_SCALE + " 之间");
        }
        return resolved;
    }

    static int positiveVersion(Integer value, int defaultValue, String label) {
        int resolved = value == null ? defaultValue : value;
        if (resolved <= 0) {
            throw new ServiceException(label + "必须为正整数");
        }
        return resolved;
    }

    static String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    // ------------------------------------------------------------ JSON

    static String normalizeJsonOrNull(String value, int maxLength, String fieldName) {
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

    static String normalizeJsonRequired(String value, int maxLength, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        return normalizeJsonOrNull(trimmed, maxLength, fieldName);
    }

    static String normalizeJsonObjectOrArrayRequired(String value, int maxLength, String fieldName) {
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

    // ------------------------------------------------------------ 受控模板与表达式

    /** 受控查询模板标识：仅允许字母/数字/下划线/点/冒号/连字符，禁止 SQL 关键字与注释/语句符号。 */
    static String normalizeControlledTemplate(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > ReportCatalogConstants.QUERY_TEMPLATE_MAX_LEN) {
            throw new ServiceException("查询模板标识超长，最多 "
                    + ReportCatalogConstants.QUERY_TEMPLATE_MAX_LEN + " 字符");
        }
        if (trimmed.contains(";") || trimmed.contains("--")
                || trimmed.contains("/*") || trimmed.contains("*/")) {
            throw new ServiceException("查询模板不允许包含 SQL 语句或注释，仅允许受控查询模板标识");
        }
        if (!SQL_TEMPLATE_PATTERN.matcher(trimmed).matches()) {
            throw new ServiceException(
                    "查询模板仅允许受控模板标识（字母、数字、下划线、点、冒号、连字符），禁止提交原始 SQL");
        }
        String[] tokens = trimmed.split("[._:-]+");
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            String upper = token.toUpperCase();
            if (FORBIDDEN_TEMPLATE_KEYWORDS.contains(upper)) {
                throw new ServiceException("查询模板不允许包含 SQL 关键字：" + upper);
            }
        }
        return trimmed;
    }

    /** 指标表达式配置：必须是合法 JSON 对象/数组，且拒绝分号、SQL 注释与明显 SQL 关键字。 */
    static String normalizeExpressionConfig(String value) {
        String trimmed = normalizeJsonObjectOrArrayRequired(value, ReportCatalogConstants.JSON_MAX_LEN,
                "指标表达式配置");
        if (trimmed.contains(";")) {
            throw new ServiceException("指标表达式配置不允许包含分号");
        }
        if (trimmed.contains("--") || trimmed.contains("/*") || trimmed.contains("*/")) {
            throw new ServiceException("指标表达式配置不允许包含 SQL 注释");
        }
        Matcher matcher = SQL_KEYWORD_PATTERN.matcher(trimmed);
        if (matcher.find()) {
            throw new ServiceException("指标表达式配置不允许包含 SQL 关键字："
                    + matcher.group(1).toUpperCase());
        }
        return trimmed;
    }

    static String normalizeReportDomain(String value) {
        String domain = ValueFormats.requireText(value, "报表业务域", DOMAIN_MAX_LEN).toUpperCase();
        if (!GAD_DOMAIN_PATTERN.matcher(domain).matches()) {
            throw new ServiceException("报表业务域必须为 GAD-01 至 GAD-11");
        }
        return domain;
    }
}
