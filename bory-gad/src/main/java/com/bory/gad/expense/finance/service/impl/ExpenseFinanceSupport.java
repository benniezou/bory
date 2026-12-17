package com.bory.gad.expense.finance.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.finance.constants.ExpenseFinanceConstants;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.regex.Pattern;

/** GAD-10 批次8C 财务域公共支撑：金额/币种/JSON/时间校验与基础归一。 */
final class ExpenseFinanceSupport {

    static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ExpenseFinanceSupport() {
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

    static String id(Long value) {
        return ValueFormats.id(value);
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
            return ExpenseFinanceConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, ExpenseFinanceConstants.MAX_PAGE_SIZE);
    }

    static Long optionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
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

    static String reasonOrDefault(String rawReason, String defaultReason) {
        String trimmed = ValueFormats.trimToNull(rawReason,
                ExpenseFinanceConstants.REASON_MAX_LEN, "原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static void assertScale(BigDecimal value, int maxScale, String label) {
        if (value != null && value.stripTrailingZeros().scale() > maxScale) {
            throw new ServiceException(label + "小数位超长，最多 " + maxScale + " 位");
        }
    }

    /** 统一落库/比较口径：DECIMAL(20,6) 六位小数 HALF_UP。 */
    static BigDecimal scaled(BigDecimal value) {
        return (value == null ? ZERO : value).setScale(
                ExpenseFinanceConstants.AMOUNT_MAX_SCALE, RoundingMode.HALF_UP);
    }

    static BigDecimal requireNonNegativeAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        ValueFormats.requireNotNegative(value, label);
        assertScale(value, ExpenseFinanceConstants.AMOUNT_MAX_SCALE, label);
        return scaled(value);
    }

    /** 对账金额：允许带符号，最多 6 位小数。 */
    static BigDecimal requireSignedAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        assertScale(value, ExpenseFinanceConstants.AMOUNT_MAX_SCALE, label);
        return scaled(value);
    }

    static BigDecimal requirePositiveAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        ValueFormats.requirePositive(value, label);
        assertScale(value, ExpenseFinanceConstants.AMOUNT_MAX_SCALE, label);
        return scaled(value);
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

    static String optionalCurrency(String value, String label) {
        String currency = upperOrNull(value);
        if (currency == null) {
            return null;
        }
        if (!CURRENCY_PATTERN.matcher(currency).matches()) {
            throw new ServiceException(label + "必须为 3 位大写字母代码");
        }
        return currency;
    }

    /** 金额平衡：gross = net + tax（按数值比较，忽略标度差异）。 */
    static void assertAmountBalance(BigDecimal net, BigDecimal tax, BigDecimal gross, String label) {
        BigDecimal netValue = net == null ? ZERO : net;
        BigDecimal taxValue = tax == null ? ZERO : tax;
        BigDecimal grossValue = gross == null ? ZERO : gross;
        if (grossValue.compareTo(netValue.add(taxValue)) != 0) {
            throw new ServiceException(label + "含税金额必须等于不含税金额与税额之和");
        }
    }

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
        } catch (JacksonException ex) {
            throw new ServiceException(fieldName + "必须是合法的 JSON");
        }
        return trimmed;
    }

    /** 解析 yyyy-MM-dd HH:mm:ss 或 ISO_LOCAL_DATE_TIME，空值返回 null。 */
    static LocalDateTime parseDateTimeOrNull(String value, String label) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(trimmed, DATE_TIME_FORMAT);
        } catch (DateTimeParseException ignored) {
            try {
                return LocalDateTime.parse(trimmed);
            } catch (DateTimeParseException ex) {
                throw new ServiceException(label + "格式不正确，应为 yyyy-MM-dd HH:mm:ss");
            }
        }
    }

    /** 确保时间不早于基线时间（库表 DATETIME 秒级精度，按秒比较）。 */
    static void assertNotBefore(LocalDateTime actual, LocalDateTime base, String message) {
        if (actual == null || base == null) {
            return;
        }
        if (actual.withNano(0).isBefore(base.withNano(0))) {
            throw new ServiceException(message);
        }
    }
}
