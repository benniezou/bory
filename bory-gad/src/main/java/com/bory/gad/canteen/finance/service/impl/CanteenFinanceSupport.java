package com.bory.gad.canteen.finance.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.finance.constants.CanteenFinanceConstants;
import com.bory.gad.canteen.finance.domain.CanteenExpense;
import com.bory.gad.common.support.ValueFormats;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 餐厅财务公共支撑（批次7C）：枚举归一、数量/金额/币种校验、实体拷贝、
 * 业务历史快照与 GAD-10 归集载荷快照（Jackson 3，金额/ID/时间统一字符串，避免二次精度损失）。
 */
final class CanteenFinanceSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private CanteenFinanceSupport() {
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

    static String defaultIfBlank(String value, String fallback, int maxLength) {
        String chosen = StringUtils.hasText(value) ? value.trim() : fallback;
        return truncate(chosen, maxLength);
    }

    static Long requireCompany(Long companyId) {
        if (companyId == null || companyId <= 0L) {
            throw new ServiceException("缺少公司ID");
        }
        return companyId;
    }

    static Long resolveCompany(Long pathCompanyId, Long bodyCompanyId) {
        if (bodyCompanyId != null && pathCompanyId != null && !bodyCompanyId.equals(pathCompanyId)) {
            throw new ServiceException("请求体公司ID与路径公司ID不一致");
        }
        return requireCompany(pathCompanyId != null ? pathCompanyId : bodyCompanyId);
    }

    static long pageNum(long pageNum) {
        return pageNum <= 0L ? 1L : pageNum;
    }

    static long pageSize(long pageSize) {
        if (pageSize <= 0L) {
            return CanteenFinanceConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, CanteenFinanceConstants.MAX_PAGE_SIZE);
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

    static String reasonOrDefault(String rawReason, String defaultReason) {
        String trimmed = ValueFormats.trimToNull(rawReason, CanteenFinanceConstants.REASON_MAX_LEN, "原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static void rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统生成，不允许手工指定");
        }
    }

    /** 费用金额：必填、> 0、保留 2 位小数（HALF_UP）。 */
    static BigDecimal requireExpenseAmount(BigDecimal value) {
        if (value == null) {
            throw new ServiceException("费用金额不能为空");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("费用金额必须大于 0");
        }
        BigDecimal normalized = value.setScale(CanteenFinanceConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("费用金额必须大于 0");
        }
        return normalized;
    }

    /** 可选非负数量/单价：保留 4 位小数（HALF_UP）。 */
    static BigDecimal optionalNotNegative(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        BigDecimal nonNegative = ValueFormats.requireNotNegative(value, label);
        return nonNegative.setScale(CanteenFinanceConstants.QUANTITY_SCALE, RoundingMode.HALF_UP);
    }

    static String requireCurrency(String value) {
        String currency = upperOrNull(value);
        if (currency == null) {
            throw new ServiceException("币种不能为空");
        }
        if (currency.length() > CanteenFinanceConstants.CURRENCY_CODE_MAX_LEN) {
            throw new ServiceException("币种超长，最多 " + CanteenFinanceConstants.CURRENCY_CODE_MAX_LEN + " 字符");
        }
        return currency;
    }

    static String optionalCurrency(String value) {
        String currency = upperOrNull(value);
        if (currency == null) {
            return null;
        }
        if (currency.length() > CanteenFinanceConstants.CURRENCY_CODE_MAX_LEN) {
            throw new ServiceException("币种超长，最多 " + CanteenFinanceConstants.CURRENCY_CODE_MAX_LEN + " 字符");
        }
        return currency;
    }

    static void assertDateRange(LocalDate start, LocalDate end, String message) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException(message);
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

    // ------------------------------------------------------------ 快照

    /** 业务历史快照（费用主档全量字段，金额/ID/时间统一字符串）。 */
    static String expenseSnapshot(CanteenExpense expense) {
        return toJson(expenseMap(expense));
    }

    /** GAD-10 费用归集交接载荷快照（费用主档核心字段 + 归集追踪字段）。 */
    static String expensePayload(CanteenExpense expense) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyId", str(expense.getCompanyId()));
        payload.put("expenseId", str(expense.getId()));
        payload.put("expenseNo", expense.getExpenseNo());
        payload.put("canteenId", str(expense.getCanteenId()));
        payload.put("expenseType", expense.getExpenseType());
        payload.put("expenseDate", date(expense.getExpenseDate()));
        payload.put("expenseDescription", expense.getExpenseDescription());
        payload.put("supplierId", str(expense.getSupplierId()));
        payload.put("quantity", decimal(expense.getQuantity()));
        payload.put("unitPrice", decimal(expense.getUnitPrice()));
        payload.put("expenseAmount", decimal(expense.getExpenseAmount()));
        payload.put("currencyCode", expense.getCurrencyCode());
        payload.put("expenseStatus", expense.getStatus());
        payload.put("confirmedBy", str(expense.getConfirmedBy()));
        payload.put("confirmedAt", dateTime(expense.getConfirmedAt()));
        payload.put("remark", expense.getRemark());
        payload.put("createdBy", str(expense.getCreatedBy()));
        payload.put("createdAt", dateTime(expense.getCreatedAt()));
        return toJson(payload);
    }

    private static Map<String, Object> expenseMap(CanteenExpense expense) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", str(expense.getId()));
        snapshot.put("companyId", str(expense.getCompanyId()));
        snapshot.put("expenseNo", expense.getExpenseNo());
        snapshot.put("canteenId", str(expense.getCanteenId()));
        snapshot.put("expenseType", expense.getExpenseType());
        snapshot.put("expenseDate", date(expense.getExpenseDate()));
        snapshot.put("expenseDescription", expense.getExpenseDescription());
        snapshot.put("supplierId", str(expense.getSupplierId()));
        snapshot.put("quantity", decimal(expense.getQuantity()));
        snapshot.put("unitPrice", decimal(expense.getUnitPrice()));
        snapshot.put("expenseAmount", decimal(expense.getExpenseAmount()));
        snapshot.put("currencyCode", expense.getCurrencyCode());
        snapshot.put("status", expense.getStatus());
        snapshot.put("confirmedBy", str(expense.getConfirmedBy()));
        snapshot.put("confirmedAt", dateTime(expense.getConfirmedAt()));
        snapshot.put("gad10CollectStatus", expense.getGad10CollectStatus());
        snapshot.put("gad10ExpenseId", str(expense.getGad10ExpenseId()));
        snapshot.put("gad10SyncedAt", dateTime(expense.getGad10SyncedAt()));
        snapshot.put("remark", expense.getRemark());
        snapshot.put("createdBy", str(expense.getCreatedBy()));
        snapshot.put("createdAt", dateTime(expense.getCreatedAt()));
        snapshot.put("updatedAt", dateTime(expense.getUpdatedAt()));
        return snapshot;
    }

    // ------------------------------------------------------------ 拷贝

    static CanteenExpense copyExpense(CanteenExpense source) {
        CanteenExpense copy = new CanteenExpense();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setExpenseNo(source.getExpenseNo());
        copy.setCanteenId(source.getCanteenId());
        copy.setExpenseType(source.getExpenseType());
        copy.setExpenseDate(source.getExpenseDate());
        copy.setExpenseDescription(source.getExpenseDescription());
        copy.setSupplierId(source.getSupplierId());
        copy.setQuantity(source.getQuantity());
        copy.setUnitPrice(source.getUnitPrice());
        copy.setExpenseAmount(source.getExpenseAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setStatus(source.getStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setGad10CollectStatus(source.getGad10CollectStatus());
        copy.setGad10ExpenseId(source.getGad10ExpenseId());
        copy.setGad10SyncedAt(source.getGad10SyncedAt());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    // ------------------------------------------------------------ 归集状态映射

    /** 交接记录状态 → 期望费用归集状态。 */
    static String expectedCollectStatus(String syncStatus) {
        if (syncStatus == null) {
            return null;
        }
        switch (syncStatus) {
            case CanteenFinanceConstants.SYNC_STATUS_PENDING:
                return CanteenFinanceConstants.COLLECT_PENDING;
            case CanteenFinanceConstants.SYNC_STATUS_SUCCESS:
                return CanteenFinanceConstants.COLLECT_SYNCED;
            case CanteenFinanceConstants.SYNC_STATUS_FAILED:
                return CanteenFinanceConstants.COLLECT_FAILED;
            case CanteenFinanceConstants.SYNC_STATUS_REVERSED:
                return CanteenFinanceConstants.COLLECT_REVERSED;
            default:
                return null;
        }
    }
}
