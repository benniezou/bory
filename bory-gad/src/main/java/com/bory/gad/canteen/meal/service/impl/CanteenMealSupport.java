package com.bory.gad.canteen.meal.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.canteen.meal.constants.CanteenMealConstants;
import com.bory.gad.canteen.meal.domain.CanteenEmployeeSubsidy;
import com.bory.gad.canteen.meal.domain.CanteenMealImportBatch;
import com.bory.gad.canteen.meal.domain.CanteenMealImportLine;
import com.bory.gad.canteen.meal.domain.CanteenMealRecord;
import com.bory.gad.canteen.meal.domain.CanteenMealRecordLine;
import com.bory.gad.canteen.meal.domain.CanteenMealReversal;
import com.bory.gad.canteen.meal.domain.CanteenSubsidyRule;
import com.bory.gad.common.support.ValueFormats;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 员工餐饮补贴与就餐管理公共支撑：枚举归一、数值/日期校验、JSON 校验与快照装配。
 */
final class CanteenMealSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final List<DateTimeFormatter> MEAL_AT_FORMATTERS = List.of(
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME);

    private CanteenMealSupport() {
    }

    // ------------------------------------------------------------ 基础

    static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    static String upperOrNull(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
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

    static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static String date(LocalDate value) {
        return value == null ? null : DATE.format(value);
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

    static long pageNum(long pageNum) {
        return pageNum <= 0L ? 1L : pageNum;
    }

    static long pageSize(long pageSize) {
        if (pageSize <= 0L) {
            return CanteenMealConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, CanteenMealConstants.MAX_PAGE_SIZE);
    }

    static void checkOptionalId(Long value, String label) {
        if (value != null && value <= 0L) {
            throw new ServiceException(label + "格式不正确");
        }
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

    static String requireCurrency(String value) {
        String text = ValueFormats.requireText(value, "币种", CanteenMealConstants.CURRENCY_CODE_MAX_LEN);
        return text.toUpperCase();
    }

    static String reasonOrDefault(String rawReason, String defaultReason) {
        String trimmed = ValueFormats.trimToNull(rawReason, CanteenMealConstants.REASON_MAX_LEN, "变更原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static String requireReason(String rawReason, String fieldLabel) {
        return ValueFormats.requireText(rawReason, fieldLabel, CanteenMealConstants.REASON_MAX_LEN);
    }

    static BigDecimal optionalAmount(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        return normalizeAmount(value, label);
    }

    static BigDecimal requireAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        return normalizeAmount(value, label);
    }

    static BigDecimal normalizeAmount(BigDecimal value, String label) {
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        if (value.stripTrailingZeros().scale() > CanteenMealConstants.AMOUNT_SCALE) {
            throw new ServiceException(label + "最多保留 " + CanteenMealConstants.AMOUNT_SCALE + " 位小数");
        }
        return value.setScale(CanteenMealConstants.AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    static BigDecimal requireQuantity(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException(label + "必须大于 0");
        }
        if (value.stripTrailingZeros().scale() > CanteenMealConstants.QUANTITY_SCALE) {
            throw new ServiceException(label + "最多保留 " + CanteenMealConstants.QUANTITY_SCALE + " 位小数");
        }
        return value;
    }

    static Integer requireLineNo(Integer value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        if (value <= 0) {
            throw new ServiceException(label + "必须大于 0");
        }
        return value;
    }

    static int notNegative(Integer value, int defaultValue, String label) {
        if (value == null) {
            return defaultValue;
        }
        if (value < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
    }

    // ------------------------------------------------------------ JSON

    static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JacksonException ex) {
            throw new ServiceException("快照序列化失败");
        }
    }

    static String requireJsonText(String value, String fieldName) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new ServiceException(fieldName + "不能为空");
        }
        if (trimmed.length() > CanteenMealConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(fieldName + "超长，最多 " + CanteenMealConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        parseJson(trimmed, fieldName);
        return trimmed;
    }

    static String requireJsonObjectText(String value, String fieldName) {
        String trimmed = requireJsonText(value, fieldName);
        JsonNode node = parseJson(trimmed, fieldName);
        if (!node.isObject()) {
            throw new ServiceException(fieldName + "必须是合法的 JSON 对象");
        }
        return trimmed;
    }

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

    static String textField(JsonNode object, String field) {
        if (object == null || !object.isObject()) {
            return null;
        }
        JsonNode node = object.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        String text = node.asText();
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    static BigDecimal decimalField(JsonNode object, String field, String label) {
        if (object == null || !object.isObject()) {
            return null;
        }
        JsonNode node = object.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        String text = trimToNull(node.asText());
        if (text == null) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    static Long longField(JsonNode object, String field, String label) {
        BigDecimal value = decimalField(object, field, label);
        if (value == null) {
            return null;
        }
        try {
            return value.longValueExact();
        } catch (ArithmeticException ex) {
            throw new ServiceException(label + "格式不正确");
        }
    }

    // ------------------------------------------------------------ 导入解析

    static LocalDateTime parseMealAt(String text) {
        String trimmed = trimToNull(text);
        if (trimmed == null) {
            throw new ServiceException("就餐时间不能为空");
        }
        for (DateTimeFormatter formatter : MEAL_AT_FORMATTERS) {
            try {
                return LocalDateTime.parse(trimmed, formatter).withNano(0);
            } catch (DateTimeParseException ignored) {
                // try next formatter
            }
        }
        try {
            return LocalDate.parse(trimmed, DATE).atStartOfDay();
        } catch (DateTimeParseException ex) {
            throw new ServiceException("就餐时间格式不正确");
        }
    }

    static ImportedMeal parseImportedMeal(JsonNode object, String fallbackExternalRecordNo) {
        if (object == null || !object.isObject()) {
            throw new ServiceException("快照必须是合法的 JSON 对象");
        }
        ImportedMeal meal = new ImportedMeal();
        meal.mealPeriodId = ValueFormats.requireId(longField(object, "mealPeriodId", "餐次ID"),
                "餐次ID");
        meal.mealAt = parseMealAt(textField(object, "mealAt"));
        meal.quantity = requireQuantity(decimalField(object, "quantity", "就餐份数"), "就餐份数");
        meal.grossAmount = requireAmount(decimalField(object, "grossAmount", "原始金额"), "原始金额");
        String currency = textField(object, "currencyCode");
        meal.currencyCode = requireCurrency(currency == null ? "CNY" : currency);
        String dinerType = textField(object, "dinerType");
        meal.dinerType = dinerType == null ? CanteenMealConstants.DINER_EMPLOYEE
                : normalizeRequired(dinerType, CanteenMealConstants.DINER_TYPES, "就餐人类型");
        String mealMethod = textField(object, "mealMethod");
        meal.mealMethod = mealMethod == null ? CanteenMealConstants.MEAL_METHOD_DINE_IN
                : normalizeRequired(mealMethod, CanteenMealConstants.MEAL_METHODS, "就餐方式");
        meal.employeeId = longField(object, "employeeId", "员工ID");
        checkOptionalId(meal.employeeId, "员工ID");
        meal.employeeName = ValueFormats.trimToNull(textField(object, "employeeName"),
                CanteenMealConstants.EMPLOYEE_NAME_MAX_LEN, "员工姓名");
        meal.departmentId = longField(object, "departmentId", "部门ID");
        checkOptionalId(meal.departmentId, "部门ID");
        meal.servicePlanId = longField(object, "servicePlanId", "供餐计划ID");
        checkOptionalId(meal.servicePlanId, "供餐计划ID");
        String paymentMethod = textField(object, "paymentMethod");
        meal.paymentMethod = paymentMethod == null ? null : normalizeOptionalOrNull(paymentMethod,
                CanteenMealConstants.PAYMENT_METHODS, "支付方式");
        String external = textField(object, "externalRecordNo");
        if (external == null) {
            external = trimToNull(fallbackExternalRecordNo);
        }
        meal.externalRecordNo = ValueFormats.requireText(external, "外部消费流水号",
                CanteenMealConstants.EXTERNAL_RECORD_NO_MAX_LEN);
        String recordSource = textField(object, "recordSource");
        meal.recordSource = recordSource == null ? CanteenMealConstants.RECORD_SOURCE_IMPORT
                : normalizeRequired(recordSource, CanteenMealConstants.RECORD_SOURCES, "就餐记录来源");
        meal.remark = ValueFormats.trimToNull(textField(object, "remark"),
                CanteenMealConstants.REMARK_MAX_LEN, "备注");
        return meal;
    }

    static Map<String, Object> importedMealMap(ImportedMeal meal) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("mealPeriodId", meal.mealPeriodId);
        map.put("mealAt", dateTime(meal.mealAt));
        map.put("quantity", meal.quantity == null ? null : meal.quantity.toPlainString());
        map.put("grossAmount", decimal(meal.grossAmount));
        map.put("currencyCode", meal.currencyCode);
        map.put("dinerType", meal.dinerType);
        map.put("mealMethod", meal.mealMethod);
        map.put("employeeId", meal.employeeId);
        map.put("employeeName", meal.employeeName);
        map.put("departmentId", meal.departmentId);
        map.put("servicePlanId", meal.servicePlanId);
        map.put("paymentMethod", meal.paymentMethod);
        map.put("externalRecordNo", meal.externalRecordNo);
        map.put("recordSource", meal.recordSource);
        map.put("remark", meal.remark);
        return map;
    }

    /** 导入行解析出的就餐要素（预检标准化与执行导入共用）。 */
    static final class ImportedMeal {
        Long mealPeriodId;
        LocalDateTime mealAt;
        BigDecimal quantity;
        BigDecimal grossAmount;
        String currencyCode;
        String dinerType;
        String mealMethod;
        Long employeeId;
        String employeeName;
        Long departmentId;
        Long servicePlanId;
        String paymentMethod;
        String externalRecordNo;
        String recordSource;
        String remark;
    }

    // ------------------------------------------------------------ 快照

    static Map<String, Object> subsidyRuleMap(CanteenSubsidyRule rule) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", rule.getId());
        snapshot.put("companyId", rule.getCompanyId());
        snapshot.put("subsidyCode", rule.getSubsidyCode());
        snapshot.put("subsidyName", rule.getSubsidyName());
        snapshot.put("employeeType", rule.getEmployeeType());
        snapshot.put("departmentId", rule.getDepartmentId());
        snapshot.put("mealPeriodId", rule.getMealPeriodId());
        snapshot.put("subsidyMethod", rule.getSubsidyMethod());
        snapshot.put("subsidyAmount", decimal(rule.getSubsidyAmount()));
        snapshot.put("subsidyRate", decimal(rule.getSubsidyRate()));
        snapshot.put("maxSubsidyAmount", decimal(rule.getMaxSubsidyAmount()));
        snapshot.put("currencyCode", rule.getCurrencyCode());
        snapshot.put("effectiveFrom", date(rule.getEffectiveFrom()));
        snapshot.put("effectiveTo", date(rule.getEffectiveTo()));
        snapshot.put("status", rule.getStatus());
        snapshot.put("createdBy", rule.getCreatedBy());
        return snapshot;
    }

    static String subsidyRuleSnapshot(CanteenSubsidyRule rule) {
        return toJson(subsidyRuleMap(rule));
    }

    static String employeeSubsidySnapshot(CanteenEmployeeSubsidy subsidy) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", subsidy.getId());
        snapshot.put("companyId", subsidy.getCompanyId());
        snapshot.put("employeeId", subsidy.getEmployeeId());
        snapshot.put("employeeName", subsidy.getEmployeeName());
        snapshot.put("subsidyRuleId", subsidy.getSubsidyRuleId());
        snapshot.put("validFrom", date(subsidy.getValidFrom()));
        snapshot.put("validTo", date(subsidy.getValidTo()));
        snapshot.put("subsidyStatus", subsidy.getSubsidyStatus());
        snapshot.put("sourceType", subsidy.getSourceType());
        snapshot.put("confirmedBy", subsidy.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(subsidy.getConfirmedAt()));
        return toJson(snapshot);
    }

    static Map<String, Object> mealRecordMap(CanteenMealRecord record) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", record.getId());
        snapshot.put("companyId", record.getCompanyId());
        snapshot.put("mealRecordNo", record.getMealRecordNo());
        snapshot.put("canteenId", record.getCanteenId());
        snapshot.put("servicePlanId", record.getServicePlanId());
        snapshot.put("mealPeriodId", record.getMealPeriodId());
        snapshot.put("employeeId", record.getEmployeeId());
        snapshot.put("employeeName", record.getEmployeeName());
        snapshot.put("departmentId", record.getDepartmentId());
        snapshot.put("dinerType", record.getDinerType());
        snapshot.put("mealMethod", record.getMealMethod());
        snapshot.put("mealAt", dateTime(record.getMealAt()));
        snapshot.put("quantity", decimal(record.getQuantity()));
        snapshot.put("grossAmount", decimal(record.getGrossAmount()));
        snapshot.put("subsidyAmount", decimal(record.getSubsidyAmount()));
        snapshot.put("payableAmount", decimal(record.getPayableAmount()));
        snapshot.put("currencyCode", record.getCurrencyCode());
        snapshot.put("paymentMethod", record.getPaymentMethod());
        snapshot.put("externalRecordNo", record.getExternalRecordNo());
        snapshot.put("recordSource", record.getRecordSource());
        snapshot.put("recordStatus", record.getRecordStatus());
        snapshot.put("recordedBy", record.getRecordedBy());
        snapshot.put("recordedAt", dateTime(record.getRecordedAt()));
        snapshot.put("remark", record.getRemark());
        return snapshot;
    }

    static String mealRecordSnapshot(CanteenMealRecord record) {
        return toJson(mealRecordMap(record));
    }

    static String mealRecordCreateSnapshot(CanteenMealRecord record, Map<String, Object> subsidySnapshot) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("record", mealRecordMap(record));
        snapshot.put("subsidyRuleSnapshot", subsidySnapshot);
        return toJson(snapshot);
    }

    static Map<String, Object> mealRecordLineMap(CanteenMealRecordLine line) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", line.getId());
        snapshot.put("mealRecordId", line.getMealRecordId());
        snapshot.put("lineNo", line.getLineNo());
        snapshot.put("dishId", line.getDishId());
        snapshot.put("dishCodeSnapshot", line.getDishCodeSnapshot());
        snapshot.put("dishNameSnapshot", line.getDishNameSnapshot());
        snapshot.put("quantity", decimal(line.getQuantity()));
        snapshot.put("unitPrice", decimal(line.getUnitPrice()));
        snapshot.put("grossAmount", decimal(line.getGrossAmount()));
        snapshot.put("subsidyAmount", decimal(line.getSubsidyAmount()));
        snapshot.put("payableAmount", decimal(line.getPayableAmount()));
        snapshot.put("currencyCode", line.getCurrencyCode());
        return snapshot;
    }

    static String mealRecordWithLinesSnapshot(CanteenMealRecord record, List<CanteenMealRecordLine> lines) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("record", mealRecordMap(record));
        List<Map<String, Object>> lineSnapshots = new ArrayList<>();
        if (lines != null) {
            for (CanteenMealRecordLine line : lines) {
                lineSnapshots.add(mealRecordLineMap(line));
            }
        }
        snapshot.put("lines", lineSnapshots);
        snapshot.put("lineCount", lineSnapshots.size());
        return toJson(snapshot);
    }

    static String reversalSnapshot(CanteenMealReversal reversal) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", reversal.getId());
        snapshot.put("companyId", reversal.getCompanyId());
        snapshot.put("reversalNo", reversal.getReversalNo());
        snapshot.put("mealRecordId", reversal.getMealRecordId());
        snapshot.put("reversalAmount", decimal(reversal.getReversalAmount()));
        snapshot.put("currencyCode", reversal.getCurrencyCode());
        snapshot.put("reversalReason", reversal.getReversalReason());
        snapshot.put("reversalStatus", reversal.getReversalStatus());
        snapshot.put("confirmedBy", reversal.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(reversal.getConfirmedAt()));
        snapshot.put("createdBy", reversal.getCreatedBy());
        return toJson(snapshot);
    }

    static String importBatchSnapshot(CanteenMealImportBatch batch) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", batch.getId());
        snapshot.put("companyId", batch.getCompanyId());
        snapshot.put("batchNo", batch.getBatchNo());
        snapshot.put("canteenId", batch.getCanteenId());
        snapshot.put("sourceSystem", batch.getSourceSystem());
        snapshot.put("fileRelationId", batch.getFileRelationId());
        snapshot.put("totalCount", batch.getTotalCount());
        snapshot.put("successCount", batch.getSuccessCount());
        snapshot.put("failureCount", batch.getFailureCount());
        snapshot.put("batchStatus", batch.getBatchStatus());
        snapshot.put("uploadedBy", batch.getUploadedBy());
        snapshot.put("uploadedAt", dateTime(batch.getUploadedAt()));
        snapshot.put("confirmedBy", batch.getConfirmedBy());
        snapshot.put("confirmedAt", dateTime(batch.getConfirmedAt()));
        snapshot.put("completedAt", dateTime(batch.getCompletedAt()));
        return toJson(snapshot);
    }

    static String importLineSnapshot(CanteenMealImportLine line) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", line.getId());
        snapshot.put("batchId", line.getBatchId());
        snapshot.put("lineNo", line.getLineNo());
        snapshot.put("sourceRecordNo", line.getSourceRecordNo());
        snapshot.put("sourceSnapshot", line.getSourceSnapshot());
        snapshot.put("normalizedSnapshot", line.getNormalizedSnapshot());
        snapshot.put("targetMealRecordId", line.getTargetMealRecordId());
        snapshot.put("lineStatus", line.getLineStatus());
        snapshot.put("errorMessage", line.getErrorMessage());
        snapshot.put("idempotencyKey", line.getIdempotencyKey());
        return toJson(snapshot);
    }

    // ------------------------------------------------------------ 副本（构建更新后快照并保留原对象用于 CAS 条件）

    static CanteenSubsidyRule copySubsidyRule(CanteenSubsidyRule source) {
        CanteenSubsidyRule copy = new CanteenSubsidyRule();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setSubsidyCode(source.getSubsidyCode());
        copy.setSubsidyName(source.getSubsidyName());
        copy.setEmployeeType(source.getEmployeeType());
        copy.setDepartmentId(source.getDepartmentId());
        copy.setMealPeriodId(source.getMealPeriodId());
        copy.setSubsidyMethod(source.getSubsidyMethod());
        copy.setSubsidyAmount(source.getSubsidyAmount());
        copy.setSubsidyRate(source.getSubsidyRate());
        copy.setMaxSubsidyAmount(source.getMaxSubsidyAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setEffectiveFrom(source.getEffectiveFrom());
        copy.setEffectiveTo(source.getEffectiveTo());
        copy.setStatus(source.getStatus());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenEmployeeSubsidy copyEmployeeSubsidy(CanteenEmployeeSubsidy source) {
        CanteenEmployeeSubsidy copy = new CanteenEmployeeSubsidy();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setEmployeeName(source.getEmployeeName());
        copy.setSubsidyRuleId(source.getSubsidyRuleId());
        copy.setValidFrom(source.getValidFrom());
        copy.setValidTo(source.getValidTo());
        copy.setSubsidyStatus(source.getSubsidyStatus());
        copy.setSourceType(source.getSourceType());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static CanteenMealRecord copyMealRecord(CanteenMealRecord source) {
        CanteenMealRecord copy = new CanteenMealRecord();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setMealRecordNo(source.getMealRecordNo());
        copy.setCanteenId(source.getCanteenId());
        copy.setServicePlanId(source.getServicePlanId());
        copy.setMealPeriodId(source.getMealPeriodId());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setEmployeeName(source.getEmployeeName());
        copy.setDepartmentId(source.getDepartmentId());
        copy.setDinerType(source.getDinerType());
        copy.setMealMethod(source.getMealMethod());
        copy.setMealAt(source.getMealAt());
        copy.setQuantity(source.getQuantity());
        copy.setGrossAmount(source.getGrossAmount());
        copy.setSubsidyAmount(source.getSubsidyAmount());
        copy.setPayableAmount(source.getPayableAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setPaymentMethod(source.getPaymentMethod());
        copy.setExternalRecordNo(source.getExternalRecordNo());
        copy.setRecordSource(source.getRecordSource());
        copy.setRecordStatus(source.getRecordStatus());
        copy.setRecordedBy(source.getRecordedBy());
        copy.setRecordedAt(source.getRecordedAt());
        copy.setRemark(source.getRemark());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    static CanteenMealReversal copyMealReversal(CanteenMealReversal source) {
        CanteenMealReversal copy = new CanteenMealReversal();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setReversalNo(source.getReversalNo());
        copy.setMealRecordId(source.getMealRecordId());
        copy.setReversalAmount(source.getReversalAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setReversalReason(source.getReversalReason());
        copy.setReversalStatus(source.getReversalStatus());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    static CanteenMealImportBatch copyImportBatch(CanteenMealImportBatch source) {
        CanteenMealImportBatch copy = new CanteenMealImportBatch();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBatchNo(source.getBatchNo());
        copy.setCanteenId(source.getCanteenId());
        copy.setSourceSystem(source.getSourceSystem());
        copy.setFileRelationId(source.getFileRelationId());
        copy.setTotalCount(source.getTotalCount());
        copy.setSuccessCount(source.getSuccessCount());
        copy.setFailureCount(source.getFailureCount());
        copy.setBatchStatus(source.getBatchStatus());
        copy.setUploadedBy(source.getUploadedBy());
        copy.setUploadedAt(source.getUploadedAt());
        copy.setConfirmedBy(source.getConfirmedBy());
        copy.setConfirmedAt(source.getConfirmedAt());
        copy.setCompletedAt(source.getCompletedAt());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    static CanteenMealImportLine copyImportLine(CanteenMealImportLine source) {
        CanteenMealImportLine copy = new CanteenMealImportLine();
        copy.setId(source.getId());
        copy.setBatchId(source.getBatchId());
        copy.setLineNo(source.getLineNo());
        copy.setSourceRecordNo(source.getSourceRecordNo());
        copy.setSourceSnapshot(source.getSourceSnapshot());
        copy.setNormalizedSnapshot(source.getNormalizedSnapshot());
        copy.setTargetMealRecordId(source.getTargetMealRecordId());
        copy.setLineStatus(source.getLineStatus());
        copy.setErrorMessage(source.getErrorMessage());
        copy.setIdempotencyKey(source.getIdempotencyKey());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }
}
