package com.bory.gad.expense.budget.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.common.utils.OptimisticLockUtils;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.expense.budget.constants.ExpenseBudgetConstants;
import com.bory.gad.expense.budget.domain.ExpenseBudget;
import com.bory.gad.expense.budget.mapper.ExpenseBudgetMapper;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/** GAD-10 批次8B 预算域公共支撑：金额精度/币种校验、余额公式、CAS 条件更新与原因归一。 */
final class ExpenseBudgetSupport {

    static final BigDecimal ZERO = BigDecimal.ZERO;

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    private ExpenseBudgetSupport() {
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
            return ExpenseBudgetConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, ExpenseBudgetConstants.MAX_PAGE_SIZE);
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

    static String normalizeModeOrDefault(String value) {
        String normalized = upperOrNull(value);
        if (normalized == null) {
            return ExpenseBudgetConstants.CONTROL_MODE_DEFAULT;
        }
        if (!ExpenseBudgetConstants.CONTROL_MODES.contains(normalized)) {
            throw new ServiceException("预算控制模式不正确：" + normalized);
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
                ExpenseBudgetConstants.REASON_MAX_LEN, "原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static void assertScale(BigDecimal value, int maxScale, String label) {
        if (value != null && value.stripTrailingZeros().scale() > maxScale) {
            throw new ServiceException(label + "小数位超长，最多 " + maxScale + " 位");
        }
    }

    static BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    /** 统一落库/比较口径：DECIMAL(20,6) 六位小数 HALF_UP。 */
    static BigDecimal scaled(BigDecimal value) {
        return zeroIfNull(value).setScale(ExpenseBudgetConstants.AMOUNT_MAX_SCALE,
                RoundingMode.HALF_UP);
    }

    static BigDecimal requirePositiveAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        ValueFormats.requirePositive(value, label);
        assertScale(value, ExpenseBudgetConstants.AMOUNT_MAX_SCALE, label);
        return value.setScale(ExpenseBudgetConstants.AMOUNT_MAX_SCALE, RoundingMode.HALF_UP);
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

    static String optionalCurrencyOrNull(String value, String label) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return requireCurrency(value, label);
    }

    static String requireIdempotencyKey(String value) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException("缺少幂等键（idempotencyKey）");
        }
        if (trimmed.length() > ExpenseBudgetConstants.IDEMPOTENCY_KEY_MAX_LEN) {
            throw new ServiceException("幂等键超长，最多 "
                    + ExpenseBudgetConstants.IDEMPOTENCY_KEY_MAX_LEN + " 字符");
        }
        return trimmed;
    }

    /** 预算可用金额公式：available = budget_amount + adjusted_amount - consumed_amount。 */
    static BigDecimal available(BigDecimal budgetAmount, BigDecimal adjustedAmount,
                                BigDecimal consumedAmount) {
        return zeroIfNull(budgetAmount).add(zeroIfNull(adjustedAmount))
                .subtract(zeroIfNull(consumedAmount))
                .setScale(ExpenseBudgetConstants.AMOUNT_MAX_SCALE, RoundingMode.HALF_UP);
    }

    /** 预算余额 CAS 条件更新：以旧 adjusted/consumed/actual/available + 状态作为乐观条件，防并发覆盖。 */
    static void updateBalances(ExpenseBudgetMapper budgetMapper, ExpenseBudget budget,
                               BigDecimal adjustedNew, BigDecimal consumedNew,
                               BigDecimal actualNew, BigDecimal availableNew,
                               Long operatorId, LocalDateTime now) {
        int rows = budgetMapper.update(null,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ExpenseBudget>lambdaUpdate()
                        .set(ExpenseBudget::getAdjustedAmount, scaled(adjustedNew))
                        .set(ExpenseBudget::getConsumedAmount, scaled(consumedNew))
                        .set(ExpenseBudget::getActualAmount, scaled(actualNew))
                        .set(ExpenseBudget::getAvailableAmount, scaled(availableNew))
                        .set(ExpenseBudget::getUpdatedBy, operatorId)
                        .set(ExpenseBudget::getUpdatedAt, now)
                        .eq(ExpenseBudget::getId, budget.getId())
                        .eq(ExpenseBudget::getCompanyId, budget.getCompanyId())
                        .eq(ExpenseBudget::getBudgetStatus, budget.getBudgetStatus())
                        .eq(ExpenseBudget::getAdjustedAmount, scaled(budget.getAdjustedAmount()))
                        .eq(ExpenseBudget::getConsumedAmount, scaled(budget.getConsumedAmount()))
                        .eq(ExpenseBudget::getActualAmount, scaled(budget.getActualAmount()))
                        .eq(ExpenseBudget::getAvailableAmount, scaled(budget.getAvailableAmount())));
        OptimisticLockUtils.checkUpdated(rows, "行政费用预算");
    }

    /** 超支预警标记：WARNING 控制模式下允许可用金额为负，但必须在流水备注中留痕。 */
    static String appendWarning(String remark, BigDecimal available) {
        String warning = ExpenseBudgetConstants.OVER_BUDGET_WARNING_PREFIX
                + "可用金额 " + decimal(scaled(available));
        String combined = remark == null ? warning : warning + "；" + remark;
        return truncate(combined, ExpenseBudgetConstants.REMARK_MAX_LEN);
    }

    /** 幂等重放比对时剥离流水备注中的超支预警前缀，还原用户原始备注。 */
    static String stripWarning(String remark) {
        if (remark == null || !remark.startsWith(ExpenseBudgetConstants.OVER_BUDGET_WARNING_PREFIX)) {
            return remark;
        }
        int separator = remark.indexOf('；');
        return separator < 0 ? null : remark.substring(separator + 1);
    }
}
