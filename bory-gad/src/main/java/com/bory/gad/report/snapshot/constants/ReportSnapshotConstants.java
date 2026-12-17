package com.bory.gad.report.snapshot.constants;

import java.util.Map;
import java.util.Set;

/**
 * GAD-11 行政报表中心批次9C 快照与集团汇总域常量与状态机：
 * 统计快照批次、统计快照明细、集团报表汇总批次、集团汇总明细。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>统计快照批次：GENERATING→SUCCESS/FAILED，SUCCESS→SUPERSEDED；FAILED/SUPERSEDED 终态；</li>
 *   <li>集团汇总批次：GENERATING→SUCCESS/FAILED；SUCCESS/FAILED 终态；</li>
 *   <li>明细：仅所属批次 GENERATING 时可追加，追加后只读（不提供修改/删除）。</li>
 * </ul>
 * 12.7 第1/2/8条：实时与月结快照明确标记口径；折算视图保存财务汇率及汇率日期；
 * 重新计算追加新批次并把同范围历史 SUCCESS 批次标记 SUPERSEDED，不覆盖历史快照与明细。
 */
public final class ReportSnapshotConstants {

    private ReportSnapshotConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_SNAPSHOT_BATCH = "GAD_REPORT_SNAPSHOT_BATCH";
    public static final String BIZ_SNAPSHOT_DATA = "GAD_REPORT_SNAPSHOT_DATA";
    public static final String BIZ_GROUP_SUMMARY_BATCH = "GAD_REPORT_GROUP_SUMMARY_BATCH";
    public static final String BIZ_GROUP_SUMMARY_LINE = "GAD_REPORT_GROUP_SUMMARY_LINE";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.rule_code）
    public static final String NUMBER_SNAPSHOT = "GAD_REPORT_SNAPSHOT";
    public static final String NUMBER_GROUP_SUMMARY = "GAD_REPORT_GROUP_SUMMARY";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_FAIL = "FAIL";
    public static final String ACTION_SUPERSEDE = "SUPERSEDE";
    public static final String ACTION_APPEND = "APPEND";

    // ------------------------------------------------------------ 快照类型
    public static final String SNAPSHOT_TYPE_DAILY = "DAILY";
    public static final String SNAPSHOT_TYPE_MONTHLY = "MONTHLY";
    public static final String SNAPSHOT_TYPE_QUARTERLY = "QUARTERLY";
    public static final String SNAPSHOT_TYPE_YEARLY = "YEARLY";
    public static final String SNAPSHOT_TYPE_MANUAL = "MANUAL";
    public static final Set<String> SNAPSHOT_TYPES = Set.of(SNAPSHOT_TYPE_DAILY,
            SNAPSHOT_TYPE_MONTHLY, SNAPSHOT_TYPE_QUARTERLY, SNAPSHOT_TYPE_YEARLY,
            SNAPSHOT_TYPE_MANUAL);

    // ------------------------------------------------------------ 币种视图
    public static final String CURRENCY_VIEW_ORIGINAL = "ORIGINAL";
    public static final String CURRENCY_VIEW_BASE = "BASE";
    public static final Set<String> CURRENCY_VIEWS = Set.of(CURRENCY_VIEW_ORIGINAL,
            CURRENCY_VIEW_BASE);

    // ------------------------------------------------------------ 统计快照批次状态
    public static final String SNAPSHOT_STATUS_GENERATING = "GENERATING";
    public static final String SNAPSHOT_STATUS_SUCCESS = "SUCCESS";
    public static final String SNAPSHOT_STATUS_FAILED = "FAILED";
    public static final String SNAPSHOT_STATUS_SUPERSEDED = "SUPERSEDED";
    public static final Set<String> SNAPSHOT_STATUSES = Set.of(SNAPSHOT_STATUS_GENERATING,
            SNAPSHOT_STATUS_SUCCESS, SNAPSHOT_STATUS_FAILED, SNAPSHOT_STATUS_SUPERSEDED);

    private static final Map<String, Set<String>> SNAPSHOT_TRANSITIONS = Map.of(
            SNAPSHOT_STATUS_GENERATING, Set.of(SNAPSHOT_STATUS_SUCCESS, SNAPSHOT_STATUS_FAILED),
            SNAPSHOT_STATUS_SUCCESS, Set.of(SNAPSHOT_STATUS_SUPERSEDED),
            SNAPSHOT_STATUS_FAILED, Set.of(),
            SNAPSHOT_STATUS_SUPERSEDED, Set.of());

    public static boolean canSnapshotTransit(String from, String to) {
        return allowed(SNAPSHOT_TRANSITIONS, from, to);
    }

    // ------------------------------------------------------------ 集团汇总模式
    public static final String SUMMARY_MODE_ORIGINAL_CURRENCY = "ORIGINAL_CURRENCY";
    public static final String SUMMARY_MODE_BASE_CURRENCY = "BASE_CURRENCY";
    public static final Set<String> SUMMARY_MODES = Set.of(SUMMARY_MODE_ORIGINAL_CURRENCY,
            SUMMARY_MODE_BASE_CURRENCY);

    // ------------------------------------------------------------ 集团汇总批次状态
    public static final String SUMMARY_STATUS_GENERATING = "GENERATING";
    public static final String SUMMARY_STATUS_SUCCESS = "SUCCESS";
    public static final String SUMMARY_STATUS_FAILED = "FAILED";
    public static final Set<String> SUMMARY_STATUSES = Set.of(SUMMARY_STATUS_GENERATING,
            SUMMARY_STATUS_SUCCESS, SUMMARY_STATUS_FAILED);

    private static final Map<String, Set<String>> SUMMARY_TRANSITIONS = Map.of(
            SUMMARY_STATUS_GENERATING, Set.of(SUMMARY_STATUS_SUCCESS, SUMMARY_STATUS_FAILED),
            SUMMARY_STATUS_SUCCESS, Set.of(),
            SUMMARY_STATUS_FAILED, Set.of());

    public static boolean canSummaryTransit(String from, String to) {
        return allowed(SUMMARY_TRANSITIONS, from, to);
    }

    // ------------------------------------------------------------ 明细追加审计状态（明细只追加，无状态列）
    public static final String DATA_STATUS_APPENDED = "APPENDED";
    public static final String LINE_STATUS_APPENDED = "APPENDED";

    // ------------------------------------------------------------ 长度与边界
    public static final int DOMAIN_MAX_LEN = 32;
    public static final int PERIOD_MAX_LEN = 32;
    public static final int DIMENSION_KEY_MAX_LEN = 255;
    public static final int JSON_MAX_LEN = 20000;
    public static final int ERROR_MESSAGE_MAX_LEN = 2000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int MAX_APPEND_ITEMS = 500;

    public static final String DEFAULT_SNAPSHOT_CREATE_REASON = "创建统计快照批次";
    public static final String DEFAULT_SNAPSHOT_COMPLETE_REASON = "完成统计快照批次";
    public static final String DEFAULT_SNAPSHOT_FAIL_REASON = "统计快照批次失败";
    public static final String DEFAULT_SNAPSHOT_SUPERSEDE_REASON = "新快照批次生效，历史快照标记为历史版本";
    public static final String DEFAULT_SNAPSHOT_DATA_APPEND_REASON = "追加统计快照明细";
    public static final String DEFAULT_GROUP_SUMMARY_CREATE_REASON = "创建集团报表汇总批次";
    public static final String DEFAULT_GROUP_SUMMARY_COMPLETE_REASON = "完成集团报表汇总批次";
    public static final String DEFAULT_GROUP_SUMMARY_FAIL_REASON = "集团报表汇总批次失败";
    public static final String DEFAULT_GROUP_SUMMARY_LINE_APPEND_REASON = "追加集团汇总明细";

    private static boolean allowed(Map<String, Set<String>> matrix, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = matrix.get(from);
        return targets != null && targets.contains(to);
    }
}
