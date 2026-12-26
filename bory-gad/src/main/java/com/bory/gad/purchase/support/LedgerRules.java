package com.bory.gad.purchase.support;

import com.bory.common.exception.ServiceException;
import com.bory.common.support.domain.StatusLog;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 台账 / 发票 / 月结 / 对账差异 / 异常工单的状态与口径常量（GAD-02.1.6~02.1.10 冻结裁决）。
 *
 * <p>放在本切片 support 里，不外溢到公共类：状态白名单与业务切片同生命周期，
 * 放进公共常量会让别的切片误用（台账只有本线读写）。
 */
public final class LedgerRules {

    // ------------------------------------------------------------ 发号规则（sys_number_rule.rule_code）

    public static final String NUMBER_MONTH_CLOSE = "GAD_MONTH_CLOSE";

    public static final String NUMBER_DIFF = "GAD_RECONCILIATION_DIFF";

    public static final String NUMBER_EXCEPTION = "GAD_EXCEPTION";

    /** 财务同步批次号池（留痕用，非业务单据号）。 */
    public static final String NUMBER_FINANCE_SYNC = "GAD_FINANCE_SYNC";

    /** 幂等 business_type 分区，避免与其它切片同键互撞。 */
    public static final String BIZ_INVOICE = "GAD_SUPPLY_INVOICE";

    public static final String BIZ_FINANCE_SYNC = "GAD_SUPPLY_FINANCE_SYNC";

    public static final String BIZ_MONTH_CLOSE = "GAD_SUPPLY_MONTH_CLOSE";

    public static final String BIZ_DIFF = "GAD_SUPPLY_RECONCILIATION_DIFF";

    public static final String BIZ_EXCEPTION = "GAD_SUPPLY_EXCEPTION";

    public static final String BIZ_REPORT = "GAD_SUPPLY_REPORT";

    // ------------------------------------------------------------ 状态日志业务类型（gad_status_log.business_type）

    /** 发票无发号规则（票号是外部编码），状态日志业务类型单独取名，与相邻切片同风格。 */
    public static final String LOG_INVOICE = "GAD_INVOICE_REGISTER";

    public static final String LOG_SYNC = "GAD_FINANCE_SYNC";

    public static final String LOG_MONTH_CLOSE = NUMBER_MONTH_CLOSE;

    public static final String LOG_DIFF = NUMBER_DIFF;

    public static final String LOG_EXCEPTION = NUMBER_EXCEPTION;

    /** 结账批次状态落在 CLOSE 维度（02.5.3.1：期间锁与审批态是独立维度）。 */
    public static final String DIM_CLOSE = StatusLog.DIM_CLOSE;

    // ------------------------------------------------------------ 通用动作码

    public static final String ACTION_REGISTER = "REGISTER";

    public static final String ACTION_UPDATE = "UPDATE";

    public static final String ACTION_REMOVE = "REMOVE";

    public static final String ACTION_RUN = "RUN";

    public static final String ACTION_SYNC = "SYNC";

    public static final String ACTION_ROLL = "ROLL_FORWARD";

    public static final String ACTION_EXPORT = "EXPORT";

    public static final String ACTION_CREATE = "CREATE";

    // ------------------------------------------------------------ 发票

    public static final String CHANNEL_MANUAL = "MANUAL";

    public static final String CHANNEL_FMS_SYNC = "FMS_SYNC";

    public static final List<String> INVOICE_TYPES = Collections.unmodifiableList(
            Arrays.asList("VAT_SPECIAL", "VAT_COMMON", "OTHER"));

    // ------------------------------------------------------------ 财务同步

    public static final String SYNC_TARGET_FMS = "FMS";

    public static final String SYNC_TYPE_INVOICE = "INVOICE";

    public static final String SYNC_TYPE_PAYMENT = "PAYMENT";

    public static final String SYNC_TYPE_PAYABLE = "PAYABLE";

    public static final String SYNC_TYPE_LEDGER = "LEDGER";

    public static final String SYNC_SUCCESS = "SUCCESS";

    public static final String SYNC_PARTIAL = "PARTIAL";

    public static final String SYNC_FAILED = "FAILED";

    /** 付款数据缺失：状态记 MISSING，字段进 missing_fields，绝不写 0。 */
    public static final String SYNC_MISSING = "MISSING";

    // ------------------------------------------------------------ 月度结账

    public static final String CLOSE_STATUS_DRAFT = "DRAFT";

    public static final String CLOSE_STATUS_SUBMITTED = "SUBMITTED";

    public static final String CLOSE_STATUS_REVIEWED = "REVIEWED";

    public static final String CLOSE_STATUS_REJECTED = "REJECTED";

    /** 批次生命周期（裁决 5）：预结/终结/被取代/取消。 */
    public static final String STATE_PROVISIONAL = "PROVISIONAL";

    public static final String STATE_FINAL = "FINAL";

    public static final String STATE_SUPERSEDED = "SUPERSEDED";

    public static final String STATE_CANCELLED = "CANCELLED";

    public static final String BATCH_PROVISIONAL = "PROVISIONAL";

    public static final String BATCH_FINAL = "FINAL";

    public static final String SNAPSHOT_LEDGER_SUMMARY = "LEDGER_SUMMARY";

    public static final String SNAPSHOT_SUPPLIER = "SUPPLIER";

    public static final String SNAPSHOT_EXECUTOR = "DIMENSION";

    public static final String SNAPSHOT_CATEGORY = "CATEGORY";

    public static final String SNAPSHOT_ITEM = "ITEM";

    // ------------------------------------------------------------ 对账差异

    public static final String DIFF_STATUS_OPEN = "OPEN";

    public static final String DIFF_STATUS_CARRY = "CARRY_FORWARD";

    public static final String DIFF_STATUS_PROCESSING = "PROCESSING";

    public static final String DIFF_STATUS_CLOSED = "CLOSED";

    public static final String DIFF_STATUS_ESCALATED = "ESCALATED";

    public static final List<String> DIFF_TYPES = Collections.unmodifiableList(Arrays.asList(
            "PROCUREMENT_VS_ACCEPTANCE", "ACCEPTANCE_VS_INVOICE", "INVOICE_VS_PAYMENT", "EXECUTION_MISSING"));

    /** 连续滚动超过 3 期未结即升级（02.1.8 §11.2 / 裁决 8）。 */
    public static final int DIFF_ESCALATE_PERIODS = 3;

    // ------------------------------------------------------------ 异常工单

    public static final String EX_OPEN = "OPEN";

    public static final String EX_ASSIGNED = "ASSIGNED";

    public static final String EX_PROCESSING = "PROCESSING";

    public static final String EX_RESOLVED = "RESOLVED";

    public static final String EX_PENDING_REVIEW = "PENDING_REVIEW";

    public static final String EX_RETURNED = "RETURNED";

    public static final String EX_CLOSED = "CLOSED";

    public static final String EX_CANCELLED = "CANCELLED";

    public static final List<String> EX_STATUSES = Collections.unmodifiableList(Arrays.asList(
            EX_OPEN, EX_ASSIGNED, EX_PROCESSING, EX_RESOLVED, EX_PENDING_REVIEW, EX_RETURNED,
            EX_CLOSED, EX_CANCELLED));

    public static final List<String> EX_TYPES = Collections.unmodifiableList(Arrays.asList(
            "EX-01", "EX-02", "EX-03", "EX-04", "EX-05", "EX-06", "EX-07", "EX-08"));

    public static final List<String> EX_SEVERITIES = Collections.unmodifiableList(
            Arrays.asList("LOW", "MEDIUM", "HIGH", "CRITICAL"));

    public static final List<String> EX_RESOLUTION_TYPES = Collections.unmodifiableList(Arrays.asList(
            "CORRECTED", "REVERSED", "WAIVED", "CLOSED_WITH_NOTE", "OTHER"));

    public static final String ACTION_ASSIGN = "ASSIGN";

    public static final String ACTION_PROCESS = "PROCESS";

    public static final String ACTION_RESOLVE = "RESOLVE";

    public static final String ACTION_SUBMIT_REVIEW = "SUBMIT_REVIEW";

    public static final String ACTION_REVIEW_APPROVE = "REVIEW_APPROVE";

    public static final String ACTION_REVIEW_REJECT = "REVIEW_REJECT";

    public static final String ACTION_CLOSE = "CLOSE";

    public static final String ACTION_REOPEN = "REOPEN";

    public static final String ACTION_ESCALATE = "ESCALATE";

    public static final String ACTION_CANCEL = "CANCEL";

    /** 异常单来源：对账差异升级自动生成的工单（02.1.10 §5.1，单向关联）。 */
    public static final String SOURCE_TYPE_DIFF = "RECONCILIATION_DIFF";

    // ------------------------------------------------------------ 报表目录（D01 固定）

    private static final Map<String, String> REPORT_CATALOG = buildReportCatalog();

    /** 数据状态标注（02.1.9 §12）。 */
    public static final String BASIS_REALTIME = "REALTIME";

    public static final String BASIS_SNAPSHOT = "SNAPSHOT";

    public static final String BASIS_PROVISIONAL = "PROVISIONAL";

    /** 单次报表取数上限：超过转异步任务，本期直接拒绝并提示收窄条件。 */
    public static final int REPORT_ROW_LIMIT = 50000;

    private LedgerRules() {
    }

    private static Map<String, String> buildReportCatalog() {
        Map<String, String> catalog = new LinkedHashMap<>();
        catalog.put("PR-01", "行政零星采购月报");
        catalog.put("PR-02", "供应商采购月报");
        catalog.put("PR-03", "供应商交易明细表");
        catalog.put("PR-04", "采购人员执行月报");
        catalog.put("PR-05", "行政采购类别分析表");
        catalog.put("PR-06", "未完成采购任务表");
        catalog.put("PR-07", "采购应付核对表");
        catalog.put("PR-08", "供应商采购排名表");
        catalog.put("PR-09", "采购预算执行表");
        catalog.put("PR-10", "月度采购差异表");
        return Collections.unmodifiableMap(catalog);
    }

    /** PR-01～PR-10 固定目录，新增自 PR-11 起，不复用废弃号（G1/G2）。 */
    public static Map<String, String> reportCatalog() {
        return REPORT_CATALOG;
    }

    public static String reportName(String reportCode) {
        String name = REPORT_CATALOG.get(reportCode);
        if (name == null) {
            throw new ServiceException("报表编号不在固定目录内（PR-01~PR-10）：" + reportCode);
        }
        return name;
    }

    /** 异常主链白名单（裁决 4）：重开是动作，OPEN 不能跳 CLOSED。 */
    public static void assertExceptionTransition(String from, String to) {
        boolean allowed;
        if (EX_OPEN.equals(from)) {
            allowed = EX_ASSIGNED.equals(to) || EX_CANCELLED.equals(to);
        } else if (EX_ASSIGNED.equals(from)) {
            allowed = EX_ASSIGNED.equals(to) || EX_PROCESSING.equals(to) || EX_CANCELLED.equals(to);
        } else if (EX_PROCESSING.equals(from)) {
            allowed = EX_RESOLVED.equals(to) || EX_PENDING_REVIEW.equals(to) || EX_CANCELLED.equals(to);
        } else if (EX_RESOLVED.equals(from)) {
            allowed = EX_PENDING_REVIEW.equals(to) || EX_PROCESSING.equals(to);
        } else if (EX_PENDING_REVIEW.equals(from)) {
            allowed = EX_CLOSED.equals(to) || EX_RETURNED.equals(to);
        } else if (EX_RETURNED.equals(from)) {
            allowed = EX_PROCESSING.equals(to) || EX_PENDING_REVIEW.equals(to) || EX_CANCELLED.equals(to);
        } else if (EX_CLOSED.equals(from)) {
            allowed = EX_PROCESSING.equals(to) || EX_ASSIGNED.equals(to);
        } else {
            allowed = false;
        }
        if (!allowed) {
            throw new ServiceException("异常工单不允许从 " + from + " 变更为 " + to);
        }
    }

    /** 差异状态白名单：CLOSED 只能由关闭动作进入，且必须填关闭原因（AC8-E08）。 */
    public static void assertDiffTransition(String from, String to) {
        boolean allowed;
        if (DIFF_STATUS_OPEN.equals(from)) {
            allowed = DIFF_STATUS_PROCESSING.equals(to) || DIFF_STATUS_CARRY.equals(to)
                    || DIFF_STATUS_CLOSED.equals(to) || DIFF_STATUS_ESCALATED.equals(to);
        } else if (DIFF_STATUS_CARRY.equals(from)) {
            allowed = DIFF_STATUS_PROCESSING.equals(to) || DIFF_STATUS_CARRY.equals(to)
                    || DIFF_STATUS_CLOSED.equals(to) || DIFF_STATUS_ESCALATED.equals(to);
        } else if (DIFF_STATUS_PROCESSING.equals(from)) {
            allowed = DIFF_STATUS_CLOSED.equals(to) || DIFF_STATUS_CARRY.equals(to)
                    || DIFF_STATUS_ESCALATED.equals(to);
        } else if (DIFF_STATUS_ESCALATED.equals(from)) {
            allowed = DIFF_STATUS_PROCESSING.equals(to) || DIFF_STATUS_CLOSED.equals(to);
        } else {
            allowed = false;
        }
        if (!allowed) {
            throw new ServiceException("对账差异不允许从 " + from + " 变更为 " + to);
        }
    }

    /** 期间键：yyyyMM，且月份合法。 */
    public static String requirePeriodKey(String periodKey) {
        if (periodKey == null || !periodKey.matches("^\\d{6}$")) {
            throw new ServiceException("统计期间格式应为 yyyyMM");
        }
        int month = Integer.parseInt(periodKey.substring(4));
        if (month < 1 || month > 12) {
            throw new ServiceException("统计期间月份不合法：" + periodKey);
        }
        return periodKey;
    }

    /** 下一期间（差异结转、月结期间推进都用它，不做跨年特例）。 */
    public static String nextPeriodKey(String periodKey) {
        String period = requirePeriodKey(periodKey);
        int year = Integer.parseInt(period.substring(0, 4));
        int month = Integer.parseInt(period.substring(4));
        if (month == 12) {
            return (year + 1) + "01";
        }
        return year + String.format("%02d", month + 1);
    }

    /** 期间是否已正式结账（FINAL/被取代批次不影响判定）。 */
    public static boolean isClosedState(String closeState) {
        return STATE_PROVISIONAL.equals(closeState) || STATE_FINAL.equals(closeState);
    }
}
