package com.bory.gad.expense.allocation.service.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.allocation.constants.ExpenseAllocationConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** GAD-10 批次8B 费用分摊域公共支撑：金额/比例/币种校验、JSON 校验、日期与原因归一。 */
final class ExpenseAllocationSupport {

    private static final Logger log = LoggerFactory.getLogger(ExpenseAllocationSupport.class);

    static final BigDecimal ZERO = BigDecimal.ZERO;
    static final BigDecimal ONE = BigDecimal.ONE;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private ExpenseAllocationSupport() {
    }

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

    static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    static String dateTime(LocalDateTime value) {
        return ValueFormats.dateTime(value);
    }

    static String decimal(BigDecimal value) {
        return ValueFormats.decimal(value);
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

    static Long resolveCompany(Long pathCompanyId, Long bodyCompanyId) {
        if (pathCompanyId != null && bodyCompanyId != null && !bodyCompanyId.equals(pathCompanyId)) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        Long chosen = pathCompanyId != null ? pathCompanyId : bodyCompanyId;
        if (chosen == null || chosen <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return chosen;
    }

    static long pageNum(long pageNum) {
        return pageNum <= 0L ? 1L : pageNum;
    }

    static long pageSize(long pageSize) {
        if (pageSize <= 0L) {
            return ExpenseAllocationConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, ExpenseAllocationConstants.MAX_PAGE_SIZE);
    }

    static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    static Long optionalId(Long value, String label) {
        checkOptionalId(value, label);
        return value;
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

    static String normalizeOptionalOrNull(String value, List<String> allowed, String label) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return null;
        }
        if (!allowed.contains(normalized)) {
            throw new ServiceException(label + "不正确：" + normalized);
        }
        return normalized;
    }

    static String requireText(String value, String label, int maxLength) {
        return ValueFormats.requireText(value, label, maxLength);
    }

    static String textOrNull(String value, int maxLength, String label) {
        return ValueFormats.trimToNull(value, maxLength, label);
    }

    static String firstNonBlank(String first, String second) {
        if (StringUtils.hasText(first)) {
            return first.trim();
        }
        return StringUtils.hasText(second) ? second.trim() : null;
    }

    static String reasonOrDefault(String rawReason, String defaultReason) {
        String trimmed = ValueFormats.trimToNull(rawReason,
                ExpenseAllocationConstants.REASON_MAX_LEN, "原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static void assertScale(BigDecimal value, int maxScale, String label) {
        if (value != null && value.stripTrailingZeros().scale() > maxScale) {
            throw new ServiceException(label + "小数位超长，最多 " + maxScale + " 位");
        }
    }

    static BigDecimal amountOrZero(BigDecimal value, String label) {
        if (value == null) {
            return ZERO;
        }
        return requireNonNegativeAmount(value, label);
    }

    static BigDecimal requireNonNegativeAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        ValueFormats.requireNotNegative(value, label);
        assertScale(value, ExpenseAllocationConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    static BigDecimal optionalNonNegativeAmount(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        ValueFormats.requireNotNegative(value, label);
        assertScale(value, ExpenseAllocationConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    static BigDecimal requirePositiveAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        ValueFormats.requirePositive(value, label);
        assertScale(value, ExpenseAllocationConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    /** 可选分摊比例：0~1，最多 8 位小数（DECIMAL(12,8)）。 */
    static BigDecimal optionalRatio(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(ZERO) < 0 || value.compareTo(ONE) > 0) {
            throw new ServiceException(label + "必须在 0 到 1 之间");
        }
        assertScale(value, ExpenseAllocationConstants.RATIO_MAX_SCALE, label);
        return value;
    }

    static String requireCurrency(String value, String label) {
        String currency = upperOrNull(value);
        if (currency == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (!CURRENCY_PATTERN.matcher(currency).matches()) {
            throw new ServiceException(label + "必须为 3 位大写字母代码");
        }
        return currency;
    }

    // ------------------------------------------------------------ JSON

    static JsonNode parseJson(String text, String fieldName) {
        try {
            JsonNode node = MAPPER.readTree(text);
            if (node == null || node.isNull() || node.isMissingNode()) {
                throw new ServiceException(fieldName + "必须是合法的 JSON");
            }
            return node;
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
    }

    static String normalizeJsonOrNull(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > ExpenseAllocationConstants.RULE_CONFIG_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 "
                    + ExpenseAllocationConstants.RULE_CONFIG_MAX_LEN + " 字符");
        }
        parseJson(trimmed, fieldName);
        return trimmed;
    }

    /**
     * 读取 rule_config.ratios 作为固定比例列表（仅当请求行未显式给出比例时作为 FIXED_RATIO/CUSTOM 的回退）。
     * 约定：{"ratios":[0.4,0.6]}，元素个数必须与目标行数一致，每个比例 0~1 且最多 8 位小数。
     */
    static List<BigDecimal> configRatios(String ruleConfig, int expectedSize) {
        JsonNode root = parseJson(ruleConfig, "分摊规则配置");
        JsonNode ratiosNode = root.get("ratios");
        if (ratiosNode == null || !ratiosNode.isArray()) {
            throw new ServiceException("分摊规则配置缺少 ratios 数组");
        }
        if (ratiosNode.size() != expectedSize) {
            throw new ServiceException("分摊规则配置 ratios 数量必须与目标行数一致");
        }
        List<BigDecimal> ratios = new ArrayList<>();
        for (int i = 0; i < ratiosNode.size(); i++) {
            JsonNode item = ratiosNode.get(i);
            if (item == null || !item.isNumber()) {
                throw new ServiceException("分摊规则配置 ratios 第 " + (i + 1) + " 项必须为数字");
            }
            ratios.add(optionalRatio(item.decimalValue(), "分摊规则配置 ratios 第 " + (i + 1) + " 项"));
        }
        return ratios;
    }

    static boolean ruleConfigSupportsRatios(String ruleConfig) {
        if (ruleConfig == null) {
            return false;
        }
        try {
            JsonNode root = MAPPER.readTree(ruleConfig);
            return root != null && root.isObject() && root.get("ratios") != null
                    && root.get("ratios").isArray();
        } catch (JacksonException ex) {
            log.warn("分摊规则配置非合法 JSON，按不支持 ratios 处理: ruleConfigLength={}",
                    ruleConfig.length(), ex);
            return false;
        }
    }
}
