package com.bory.gad.meeting.minutes.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.meeting.minutes.constants.MeetingMinutesConstants;
import com.bory.gad.meeting.minutes.domain.MeetingExpense;
import com.bory.gad.meeting.minutes.domain.MeetingExpenseLine;
import com.bory.gad.meeting.minutes.domain.MeetingMinutes;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * GAD-04 批次5E（会议纪要/会议决议/会议费用登记/费用归集交接）公共支撑：
 * 枚举归一、文本与金额校验、日期指纹、编号防手工、版本快照与归集载荷 JSON 序列化。
 */
final class MinutesSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private MinutesSupport() {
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

    /** 必填金额（允许 0 元，不允许负数）。 */
    static BigDecimal requireAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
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

    // ------------------------------------------------------------ 文本/原因/币种

    static String textOrNull(String value, int maxLength, String fieldName) {
        return ValueFormats.trimToNull(value, maxLength, fieldName);
    }

    static String requireText(String value, String fieldName, int maxLength) {
        return ValueFormats.requireText(value, fieldName, maxLength);
    }

    static String requireReason(String raw, String label) {
        return requireText(raw, label, MeetingMinutesConstants.REASON_MAX_LEN);
    }

    static String requireCurrency(String value) {
        String currency = upperOrNull(value);
        if (currency == null) {
            throw new ServiceException("币种不能为空");
        }
        if (currency.length() > MeetingMinutesConstants.CURRENCY_MAX_LEN) {
            throw new ServiceException("币种超长，最多 " + MeetingMinutesConstants.CURRENCY_MAX_LEN + " 字符");
        }
        return currency;
    }

    // ------------------------------------------------------------ 编号

    static void rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统自动生成，不允许手工指定");
        }
    }

    // ------------------------------------------------------------ 时间/指纹

    static String date(LocalDate value) {
        return value == null ? null : value.toString();
    }

    static String fp(LocalDateTime value) {
        return value == null ? null : value.toString();
    }

    static String fp(LocalDate value) {
        return value == null ? null : value.toString();
    }

    static String fp(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    // ------------------------------------------------------------ JSON 快照

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    /** 会议纪要版本全量内容快照（gad_meeting_minutes_version.content_snapshot）。 */
    static String minutesSnapshot(MeetingMinutes minutes, int versionNo, String changeReason) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("minutesId", minutes.getId());
        snapshot.put("minutesNo", minutes.getMinutesNo());
        snapshot.put("meetingId", minutes.getMeetingId());
        snapshot.put("versionNo", versionNo);
        snapshot.put("minutesTitle", minutes.getMinutesTitle());
        snapshot.put("minutesContent", minutes.getMinutesContent());
        snapshot.put("recorderId", minutes.getRecorderId());
        snapshot.put("recordedAt", ValueFormats.dateTime(minutes.getRecordedAt()));
        snapshot.put("changeReason", changeReason);
        return toJson(snapshot);
    }

    /** 会议费用归集交接载荷快照（主档 + 明细，金额/ID/时间统一字符串，避免二次精度损失）。 */
    static String expensePayload(MeetingExpense expense, List<MeetingExpenseLine> lines) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyId", str(expense.getCompanyId()));
        payload.put("expenseId", str(expense.getId()));
        payload.put("expenseNo", expense.getExpenseNo());
        payload.put("meetingId", str(expense.getMeetingId()));
        payload.put("expenseType", expense.getExpenseType());
        payload.put("expenseDate", date(expense.getExpenseDate()));
        payload.put("expenseDescription", expense.getExpenseDescription());
        payload.put("supplierId", str(expense.getSupplierId()));
        payload.put("quantity", ValueFormats.decimal(expense.getQuantity()));
        payload.put("unitPrice", ValueFormats.decimal(expense.getUnitPrice()));
        payload.put("amount", ValueFormats.decimal(expense.getAmount()));
        payload.put("taxAmount", ValueFormats.decimal(expense.getTaxAmount()));
        payload.put("currencyCode", expense.getCurrencyCode());
        payload.put("exchangeRate", ValueFormats.decimal(expense.getExchangeRate()));
        payload.put("baseCurrencyAmount", ValueFormats.decimal(expense.getBaseCurrencyAmount()));
        payload.put("costCenterId", str(expense.getCostCenterId()));
        payload.put("expenseCategoryId", str(expense.getExpenseCategoryId()));
        payload.put("registeredBy", str(expense.getRegisteredBy()));
        payload.put("registeredAt", ValueFormats.dateTime(expense.getRegisteredAt()));
        payload.put("confirmedBy", str(expense.getConfirmedBy()));
        payload.put("confirmedAt", ValueFormats.dateTime(expense.getConfirmedAt()));
        payload.put("remark", expense.getRemark());
        List<Map<String, Object>> linePayloads = new ArrayList<>();
        if (lines != null) {
            for (MeetingExpenseLine line : lines) {
                if (line == null) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("lineNo", line.getLineNo());
                item.put("expenseItem", line.getExpenseItem());
                item.put("expenseDescription", line.getExpenseDescription());
                item.put("quantity", ValueFormats.decimal(line.getQuantity()));
                item.put("unitCode", line.getUnitCode());
                item.put("unitPrice", ValueFormats.decimal(line.getUnitPrice()));
                item.put("amount", ValueFormats.decimal(line.getAmount()));
                item.put("taxAmount", ValueFormats.decimal(line.getTaxAmount()));
                item.put("currencyCode", line.getCurrencyCode());
                item.put("sourceServiceLineId", str(line.getSourceServiceLineId()));
                linePayloads.add(item);
            }
        }
        payload.put("lines", linePayloads);
        return toJson(payload);
    }
}
