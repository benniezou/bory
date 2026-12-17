package com.bory.gad.expense.bill.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.bill.constants.ExpenseBillConstants;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/** GAD-10 批次8A 费用单据域公共支撑：币种/金额/税率/汇率校验、金额平衡校验与基础归一。 */
final class ExpenseBillSupport {

    static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private ExpenseBillSupport() {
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
            return ExpenseBillConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, ExpenseBillConstants.MAX_PAGE_SIZE);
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
        String trimmed = ValueFormats.trimToNull(rawReason, ExpenseBillConstants.REASON_MAX_LEN, "原因");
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
        assertScale(value, ExpenseBillConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    static BigDecimal optionalNonNegativeAmount(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        ValueFormats.requireNotNegative(value, label);
        assertScale(value, ExpenseBillConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    static BigDecimal requirePositiveAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        ValueFormats.requirePositive(value, label);
        assertScale(value, ExpenseBillConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    static BigDecimal optionalPositiveAmount(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        ValueFormats.requirePositive(value, label);
        assertScale(value, ExpenseBillConstants.AMOUNT_MAX_SCALE, label);
        return value;
    }

    /** 可选税率：0~1，最多 4 位小数。 */
    static BigDecimal optionalTaxRate(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException(label + "必须在 0 到 1 之间");
        }
        assertScale(value, ExpenseBillConstants.TAX_RATE_MAX_SCALE, label);
        return value;
    }

    /** 可选汇率：>0，最多 10 位小数。 */
    static BigDecimal optionalExchangeRate(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        ValueFormats.requirePositive(value, label);
        assertScale(value, ExpenseBillConstants.EXCHANGE_RATE_MAX_SCALE, label);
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

    static Integer flag(Integer value, String label) {
        if (value == null) {
            return 0;
        }
        if (value != 0 && value != 1) {
            throw new ServiceException(label + "只能为 0 或 1");
        }
        return value;
    }

    static Integer integerNotNegative(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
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

    static int versionOf(Integer version) {
        return version == null ? 0 : version;
    }
}
