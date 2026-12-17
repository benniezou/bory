package com.bory.gad.dorm.fee.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.ValueFormats;
import com.bory.gad.dorm.fee.constants.DormFeeConstants;
import com.bory.gad.dorm.fee.domain.DormBill;
import com.bory.gad.dorm.fee.domain.DormBillLine;
import com.bory.gad.dorm.fee.domain.DormExpenseSyncLog;
import com.bory.gad.dorm.fee.domain.DormFeeRule;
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
import java.util.regex.Pattern;

/**
 * 宿舍收费与费用归集公共支撑：枚举归一、金额/币种/账期校验、实体拷贝、
 * 业务历史快照、收费规则计算快照与归集载荷快照（Jackson 3，金额/ID/时间统一字符串）。
 */
final class DormFeeSupport {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Pattern BILLING_PERIOD = Pattern.compile(DormFeeConstants.BILLING_PERIOD_REGEX);

    private DormFeeSupport() {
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
            return DormFeeConstants.DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, DormFeeConstants.MAX_PAGE_SIZE);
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
        String trimmed = ValueFormats.trimToNull(rawReason, DormFeeConstants.REASON_MAX_LEN, "原因");
        return trimmed == null ? defaultReason : trimmed;
    }

    static void rejectManualNumber(String value, String label) {
        if (StringUtils.hasText(value)) {
            throw new ServiceException(label + "由系统生成，不允许手工指定");
        }
    }

    /** 必填金额（允许 0，不允许负数）。 */
    static BigDecimal requireAmount(BigDecimal value, String label) {
        if (value == null) {
            throw new ServiceException(label + "不能为空");
        }
        return ValueFormats.requireNotNegative(value, label);
    }

    static BigDecimal optionalNotNegative(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        return ValueFormats.requireNotNegative(value, label);
    }

    static String requireCurrency(String value) {
        String currency = upperOrNull(value);
        if (currency == null) {
            throw new ServiceException("币种不能为空");
        }
        if (currency.length() > DormFeeConstants.CURRENCY_MAX_LEN) {
            throw new ServiceException("币种超长，最多 " + DormFeeConstants.CURRENCY_MAX_LEN + " 字符");
        }
        return currency;
    }

    /** 必填账期 YYYY-MM。 */
    static String requireBillingPeriod(String value) {
        String period = trimToNull(value);
        if (period == null) {
            throw new ServiceException("账期不能为空");
        }
        if (!BILLING_PERIOD.matcher(period).matches()) {
            throw new ServiceException("账期格式不正确，应为 YYYY-MM：" + period);
        }
        return period;
    }

    /** 可选账期 YYYY-MM（查询过滤用）。 */
    static String optionalBillingPeriod(String value) {
        String period = trimToNull(value);
        if (period == null) {
            return null;
        }
        if (!BILLING_PERIOD.matcher(period).matches()) {
            throw new ServiceException("账期格式不正确，应为 YYYY-MM：" + period);
        }
        return period;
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

    /** 校验并规范化传入的 JSON 文本（空返回 null，非法 JSON 抛出业务异常）。 */
    static String normalizeJsonOrNull(String raw, String label) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            return null;
        }
        if (trimmed.length() > DormFeeConstants.SNAPSHOT_MAX_LEN) {
            throw new ServiceException(label + "超长，最多 " + DormFeeConstants.SNAPSHOT_MAX_LEN + " 字符");
        }
        try {
            MAPPER.readValue(trimmed, Object.class);
        } catch (JacksonException ex) {
            throw new ServiceException(label + "格式不正确");
        }
        return trimmed;
    }

    // ------------------------------------------------------------ 快照

    static String billSnapshot(DormBill bill) {
        return toJson(billMap(bill));
    }

    static String billWithLinesSnapshot(DormBill bill, List<DormBillLine> lines) {
        Map<String, Object> snapshot = billMap(bill);
        snapshot.put("lines", lineRows(lines));
        return toJson(snapshot);
    }

    private static Map<String, Object> billMap(DormBill bill) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("companyId", str(bill.getCompanyId()));
        snapshot.put("billNo", bill.getBillNo());
        snapshot.put("employeeId", str(bill.getEmployeeId()));
        snapshot.put("employeeName", bill.getEmployeeName());
        snapshot.put("allocationId", str(bill.getAllocationId()));
        snapshot.put("buildingId", str(bill.getBuildingId()));
        snapshot.put("roomId", str(bill.getRoomId()));
        snapshot.put("bedId", str(bill.getBedId()));
        snapshot.put("billingPeriod", bill.getBillingPeriod());
        snapshot.put("billingStartDate", date(bill.getBillingStartDate()));
        snapshot.put("billingEndDate", date(bill.getBillingEndDate()));
        snapshot.put("totalAmount", decimal(bill.getTotalAmount()));
        snapshot.put("paidAmount", decimal(bill.getPaidAmount()));
        snapshot.put("outstandingAmount", decimal(bill.getOutstandingAmount()));
        snapshot.put("currencyCode", bill.getCurrencyCode());
        snapshot.put("billStatus", bill.getBillStatus());
        snapshot.put("issuedAt", dateTime(bill.getIssuedAt()));
        snapshot.put("confirmedBy", str(bill.getConfirmedBy()));
        snapshot.put("confirmedAt", dateTime(bill.getConfirmedAt()));
        snapshot.put("gad10CollectStatus", bill.getGad10CollectStatus());
        snapshot.put("gad10ExpenseId", str(bill.getGad10ExpenseId()));
        snapshot.put("gad10SyncedAt", dateTime(bill.getGad10SyncedAt()));
        snapshot.put("remark", bill.getRemark());
        snapshot.put("createdBy", str(bill.getCreatedBy()));
        return snapshot;
    }

    static String lineSnapshot(DormBillLine line) {
        return toJson(lineRows(List.of(line)).get(0));
    }

    static String lineListSnapshot(List<DormBillLine> lines) {
        return toJson(lineRows(lines));
    }

    private static List<Map<String, Object>> lineRows(List<DormBillLine> lines) {
        List<Map<String, Object>> rows = new ArrayList<>();
        if (lines != null) {
            for (DormBillLine line : lines) {
                if (line == null) {
                    continue;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("lineId", str(line.getId()));
                row.put("lineNo", line.getLineNo());
                row.put("feeType", line.getFeeType());
                row.put("feeRuleId", str(line.getFeeRuleId()));
                row.put("feeDescription", line.getFeeDescription());
                row.put("quantity", decimal(line.getQuantity()));
                row.put("unitCode", line.getUnitCode());
                row.put("unitPrice", decimal(line.getUnitPrice()));
                row.put("amount", decimal(line.getAmount()));
                row.put("currencyCode", line.getCurrencyCode());
                row.put("usageStartDate", date(line.getUsageStartDate()));
                row.put("usageEndDate", date(line.getUsageEndDate()));
                row.put("calculationSnapshot", line.getCalculationSnapshot());
                rows.add(row);
            }
        }
        return rows;
    }

    /**
     * 收费规则计算快照（gad_dormitory_bill_line.calculation_snapshot）：
     * 固化规则版本字段（规则编码/名称/收费类型/计费方式/单价/币种/生效区间/状态快照）
     * 与本次计费依据（数量/单价/金额/使用日期），历史账单不随新标准生效而改变。
     */
    static String calculationSnapshot(DormFeeRule rule, DormBillLine line, LocalDateTime capturedAt) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("source", rule == null ? "MANUAL" : "FEE_RULE");
        snapshot.put("capturedAt", dateTime(capturedAt));
        if (rule != null) {
            Map<String, Object> ruleMap = new LinkedHashMap<>();
            ruleMap.put("feeRuleId", str(rule.getId()));
            ruleMap.put("ruleCode", rule.getRuleCode());
            ruleMap.put("ruleName", rule.getRuleName());
            ruleMap.put("feeType", rule.getFeeType());
            ruleMap.put("chargeMethod", rule.getChargeMethod());
            ruleMap.put("unitPrice", decimal(rule.getUnitPrice()));
            ruleMap.put("unitCode", rule.getUnitCode());
            ruleMap.put("currencyCode", rule.getCurrencyCode());
            ruleMap.put("effectiveFrom", date(rule.getEffectiveFrom()));
            ruleMap.put("effectiveTo", date(rule.getEffectiveTo()));
            ruleMap.put("status", rule.getStatus());
            snapshot.put("rule", ruleMap);
        }
        Map<String, Object> basis = new LinkedHashMap<>();
        basis.put("feeType", line.getFeeType());
        basis.put("quantity", decimal(line.getQuantity()));
        basis.put("unitCode", line.getUnitCode());
        basis.put("unitPrice", decimal(line.getUnitPrice()));
        basis.put("amount", decimal(line.getAmount()));
        basis.put("currencyCode", line.getCurrencyCode());
        basis.put("usageStartDate", date(line.getUsageStartDate()));
        basis.put("usageEndDate", date(line.getUsageEndDate()));
        snapshot.put("line", basis);
        return toJson(snapshot);
    }

    /** 费用归集交接载荷快照（账单主档 + 全部明细；金额/ID/时间统一字符串，避免二次精度损失）。 */
    static String billPayload(DormBill bill, List<DormBillLine> lines) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("companyId", str(bill.getCompanyId()));
        payload.put("billId", str(bill.getId()));
        payload.put("billNo", bill.getBillNo());
        payload.put("employeeId", str(bill.getEmployeeId()));
        payload.put("employeeName", bill.getEmployeeName());
        payload.put("allocationId", str(bill.getAllocationId()));
        payload.put("buildingId", str(bill.getBuildingId()));
        payload.put("roomId", str(bill.getRoomId()));
        payload.put("bedId", str(bill.getBedId()));
        payload.put("billingPeriod", bill.getBillingPeriod());
        payload.put("billingStartDate", date(bill.getBillingStartDate()));
        payload.put("billingEndDate", date(bill.getBillingEndDate()));
        payload.put("totalAmount", decimal(bill.getTotalAmount()));
        payload.put("paidAmount", decimal(bill.getPaidAmount()));
        payload.put("outstandingAmount", decimal(bill.getOutstandingAmount()));
        payload.put("currencyCode", bill.getCurrencyCode());
        payload.put("billStatus", bill.getBillStatus());
        payload.put("issuedAt", dateTime(bill.getIssuedAt()));
        payload.put("confirmedBy", str(bill.getConfirmedBy()));
        payload.put("confirmedAt", dateTime(bill.getConfirmedAt()));
        payload.put("remark", bill.getRemark());
        payload.put("lines", lineRows(lines));
        return toJson(payload);
    }

    // ------------------------------------------------------------ 拷贝

    static DormFeeRule copyRule(DormFeeRule source) {
        DormFeeRule copy = new DormFeeRule();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setRuleCode(source.getRuleCode());
        copy.setRuleName(source.getRuleName());
        copy.setFeeType(source.getFeeType());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomTypeId(source.getRoomTypeId());
        copy.setRoomId(source.getRoomId());
        copy.setChargeMethod(source.getChargeMethod());
        copy.setUnitPrice(source.getUnitPrice());
        copy.setUnitCode(source.getUnitCode());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setEffectiveFrom(source.getEffectiveFrom());
        copy.setEffectiveTo(source.getEffectiveTo());
        copy.setStatus(source.getStatus());
        copy.setRemark(source.getRemark());
        copy.setCreatedBy(source.getCreatedBy());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    static DormBill copyBill(DormBill source) {
        DormBill copy = new DormBill();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBillNo(source.getBillNo());
        copy.setEmployeeId(source.getEmployeeId());
        copy.setEmployeeName(source.getEmployeeName());
        copy.setAllocationId(source.getAllocationId());
        copy.setBuildingId(source.getBuildingId());
        copy.setRoomId(source.getRoomId());
        copy.setBedId(source.getBedId());
        copy.setBillingPeriod(source.getBillingPeriod());
        copy.setBillingStartDate(source.getBillingStartDate());
        copy.setBillingEndDate(source.getBillingEndDate());
        copy.setTotalAmount(source.getTotalAmount());
        copy.setPaidAmount(source.getPaidAmount());
        copy.setOutstandingAmount(source.getOutstandingAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setBillStatus(source.getBillStatus());
        copy.setIssuedAt(source.getIssuedAt());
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

    static DormBillLine copyLine(DormBillLine source) {
        DormBillLine copy = new DormBillLine();
        copy.setId(source.getId());
        copy.setBillId(source.getBillId());
        copy.setLineNo(source.getLineNo());
        copy.setFeeType(source.getFeeType());
        copy.setFeeRuleId(source.getFeeRuleId());
        copy.setFeeDescription(source.getFeeDescription());
        copy.setQuantity(source.getQuantity());
        copy.setUnitCode(source.getUnitCode());
        copy.setUnitPrice(source.getUnitPrice());
        copy.setAmount(source.getAmount());
        copy.setCurrencyCode(source.getCurrencyCode());
        copy.setUsageStartDate(source.getUsageStartDate());
        copy.setUsageEndDate(source.getUsageEndDate());
        copy.setCalculationSnapshot(source.getCalculationSnapshot());
        copy.setCreatedAt(source.getCreatedAt());
        return copy;
    }

    static DormExpenseSyncLog copySyncLog(DormExpenseSyncLog source) {
        DormExpenseSyncLog copy = new DormExpenseSyncLog();
        copy.setId(source.getId());
        copy.setCompanyId(source.getCompanyId());
        copy.setBillId(source.getBillId());
        copy.setSyncKey(source.getSyncKey());
        copy.setTargetModule(source.getTargetModule());
        copy.setTargetRecordId(source.getTargetRecordId());
        copy.setPayloadSnapshot(source.getPayloadSnapshot());
        copy.setSyncStatus(source.getSyncStatus());
        copy.setAttemptCount(source.getAttemptCount());
        copy.setLastAttemptAt(source.getLastAttemptAt());
        copy.setResultMessage(source.getResultMessage());
        copy.setCreatedAt(source.getCreatedAt());
        copy.setUpdatedAt(source.getUpdatedAt());
        return copy;
    }

    // ------------------------------------------------------------ 归集状态映射

    /** 交接记录状态 → 期望账单归集状态。 */
    static String expectedCollectStatus(String syncStatus) {
        if (syncStatus == null) {
            return null;
        }
        switch (syncStatus) {
            case DormFeeConstants.SYNC_STATUS_PENDING:
                return DormFeeConstants.COLLECT_PENDING;
            case DormFeeConstants.SYNC_STATUS_SUCCESS:
                return DormFeeConstants.COLLECT_SYNCED;
            case DormFeeConstants.SYNC_STATUS_FAILED:
                return DormFeeConstants.COLLECT_FAILED;
            case DormFeeConstants.SYNC_STATUS_REVERSED:
                return DormFeeConstants.COLLECT_REVERSED;
            default:
                return null;
        }
    }
}
