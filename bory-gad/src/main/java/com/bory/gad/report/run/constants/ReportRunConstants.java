package com.bory.gad.report.run.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-11 行政报表中心批次9B 报表运行域常量与状态机：
 * 用户查询方案、报表运行记录、运行结果文件、导出任务、定时运行计划。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>查询方案：profile_status 仅 ACTIVE/INACTIVE，可双向切换；visibility 仅 PRIVATE/SHARED；</li>
 *   <li>报表运行：PENDING→RUNNING→SUCCESS/FAILED/CANCELLED，PENDING→CANCELLED，
 *       SUCCESS/FAILED/CANCELLED 终态；</li>
 *   <li>运行结果文件：ACTIVE→INACTIVE（失效/停用），INACTIVE 不可重复停用；</li>
 *   <li>导出任务：PENDING→RUNNING→SUCCESS/FAILED/CANCELLED，PENDING→CANCELLED，
 *       SUCCESS→EXPIRED；FAILED/CANCELLED/EXPIRED 终态；</li>
 *   <li>定时计划：ACTIVE↔PAUSED，ACTIVE/PAUSED→INACTIVE，INACTIVE→ACTIVE；
 *       仅 ACTIVE/PAUSED 可编辑。</li>
 * </ul>
 */
public final class ReportRunConstants {

    private ReportRunConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_QUERY_PROFILE = "GAD_REPORT_QUERY_PROFILE";
    public static final String BIZ_RUN = "GAD_REPORT_RUN";
    public static final String BIZ_RUN_FILE = "GAD_REPORT_RUN_FILE";
    public static final String BIZ_EXPORT_TASK = "GAD_REPORT_EXPORT_TASK";
    public static final String BIZ_SCHEDULE = "GAD_REPORT_SCHEDULE";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.rule_code）
    public static final String NUMBER_RUN = "GAD_REPORT_RUN";
    public static final String NUMBER_EXPORT = "GAD_REPORT_EXPORT";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS";
    public static final String ACTION_SET_DEFAULT = "SET_DEFAULT";
    public static final String ACTION_START = "START";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_FAIL = "FAIL";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_INVALIDATE = "INVALIDATE";
    public static final String ACTION_EXPIRE = "EXPIRE";

    // ------------------------------------------------------------ 查询方案枚举
    public static final String VISIBILITY_PRIVATE = "PRIVATE";
    public static final String VISIBILITY_SHARED = "SHARED";
    public static final Set<String> VISIBILITIES = Set.of(VISIBILITY_PRIVATE, VISIBILITY_SHARED);

    public static final String PROFILE_STATUS_ACTIVE = "ACTIVE";
    public static final String PROFILE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> PROFILE_STATUSES = Set.of(PROFILE_STATUS_ACTIVE,
            PROFILE_STATUS_INACTIVE);

    // ------------------------------------------------------------ 报表运行枚举
    public static final String EXECUTION_TYPE_MANUAL = "MANUAL";
    public static final String EXECUTION_TYPE_SCHEDULED = "SCHEDULED";
    public static final String EXECUTION_TYPE_SUBSCRIPTION = "SUBSCRIPTION";
    public static final Set<String> EXECUTION_TYPES = Set.of(EXECUTION_TYPE_MANUAL,
            EXECUTION_TYPE_SCHEDULED, EXECUTION_TYPE_SUBSCRIPTION);

    public static final String CURRENCY_VIEW_ORIGINAL = "ORIGINAL";
    public static final String CURRENCY_VIEW_BASE = "BASE";
    public static final String CURRENCY_VIEW_MIXED = "MIXED";
    public static final Set<String> CURRENCY_VIEWS = Set.of(CURRENCY_VIEW_ORIGINAL,
            CURRENCY_VIEW_BASE, CURRENCY_VIEW_MIXED);

    public static final String RUN_STATUS_PENDING = "PENDING";
    public static final String RUN_STATUS_RUNNING = "RUNNING";
    public static final String RUN_STATUS_SUCCESS = "SUCCESS";
    public static final String RUN_STATUS_FAILED = "FAILED";
    public static final String RUN_STATUS_CANCELLED = "CANCELLED";
    public static final Set<String> RUN_STATUSES = Set.of(RUN_STATUS_PENDING, RUN_STATUS_RUNNING,
            RUN_STATUS_SUCCESS, RUN_STATUS_FAILED, RUN_STATUS_CANCELLED);

    private static final Map<String, Set<String>> RUN_TRANSITIONS = Map.of(
            RUN_STATUS_PENDING, Set.of(RUN_STATUS_RUNNING, RUN_STATUS_CANCELLED),
            RUN_STATUS_RUNNING, Set.of(RUN_STATUS_SUCCESS, RUN_STATUS_FAILED, RUN_STATUS_CANCELLED),
            RUN_STATUS_SUCCESS, Set.of(),
            RUN_STATUS_FAILED, Set.of(),
            RUN_STATUS_CANCELLED, Set.of());

    public static boolean canRunTransit(String from, String to) {
        return allowed(RUN_TRANSITIONS, from, to);
    }

    // ------------------------------------------------------------ 运行结果文件枚举
    public static final String FILE_TYPE_EXCEL = "EXCEL";
    public static final String FILE_TYPE_PDF = "PDF";
    public static final String FILE_TYPE_CSV = "CSV";
    public static final String FILE_TYPE_IMAGE = "IMAGE";
    public static final String FILE_TYPE_OTHER = "OTHER";
    public static final Set<String> FILE_TYPES = Set.of(FILE_TYPE_EXCEL, FILE_TYPE_PDF,
            FILE_TYPE_CSV, FILE_TYPE_IMAGE, FILE_TYPE_OTHER);

    public static final String FILE_STATUS_ACTIVE = "ACTIVE";
    public static final String FILE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> FILE_STATUSES = Set.of(FILE_STATUS_ACTIVE, FILE_STATUS_INACTIVE);

    // ------------------------------------------------------------ 导出任务枚举
    public static final String EXPORT_FORMAT_XLSX = "XLSX";
    public static final String EXPORT_FORMAT_CSV = "CSV";
    public static final String EXPORT_FORMAT_PDF = "PDF";
    public static final Set<String> EXPORT_FORMATS = Set.of(EXPORT_FORMAT_XLSX, EXPORT_FORMAT_CSV,
            EXPORT_FORMAT_PDF);

    public static final String TASK_STATUS_PENDING = "PENDING";
    public static final String TASK_STATUS_RUNNING = "RUNNING";
    public static final String TASK_STATUS_SUCCESS = "SUCCESS";
    public static final String TASK_STATUS_FAILED = "FAILED";
    public static final String TASK_STATUS_CANCELLED = "CANCELLED";
    public static final String TASK_STATUS_EXPIRED = "EXPIRED";
    public static final Set<String> TASK_STATUSES = Set.of(TASK_STATUS_PENDING, TASK_STATUS_RUNNING,
            TASK_STATUS_SUCCESS, TASK_STATUS_FAILED, TASK_STATUS_CANCELLED, TASK_STATUS_EXPIRED);

    private static final Map<String, Set<String>> TASK_TRANSITIONS = Map.of(
            TASK_STATUS_PENDING, Set.of(TASK_STATUS_RUNNING, TASK_STATUS_CANCELLED),
            TASK_STATUS_RUNNING, Set.of(TASK_STATUS_SUCCESS, TASK_STATUS_FAILED,
                    TASK_STATUS_CANCELLED),
            TASK_STATUS_SUCCESS, Set.of(TASK_STATUS_EXPIRED),
            TASK_STATUS_FAILED, Set.of(),
            TASK_STATUS_CANCELLED, Set.of(),
            TASK_STATUS_EXPIRED, Set.of());

    public static boolean canTaskTransit(String from, String to) {
        return allowed(TASK_TRANSITIONS, from, to);
    }

    // ------------------------------------------------------------ 定时计划枚举
    public static final String SCHEDULE_TYPE_DAILY = "DAILY";
    public static final String SCHEDULE_TYPE_WEEKLY = "WEEKLY";
    public static final String SCHEDULE_TYPE_MONTHLY = "MONTHLY";
    public static final String SCHEDULE_TYPE_QUARTERLY = "QUARTERLY";
    public static final String SCHEDULE_TYPE_YEARLY = "YEARLY";
    public static final String SCHEDULE_TYPE_CRON = "CRON";
    public static final Set<String> SCHEDULE_TYPES = Set.of(SCHEDULE_TYPE_DAILY,
            SCHEDULE_TYPE_WEEKLY, SCHEDULE_TYPE_MONTHLY, SCHEDULE_TYPE_QUARTERLY,
            SCHEDULE_TYPE_YEARLY, SCHEDULE_TYPE_CRON);

    public static final String SCHEDULE_STATUS_ACTIVE = "ACTIVE";
    public static final String SCHEDULE_STATUS_PAUSED = "PAUSED";
    public static final String SCHEDULE_STATUS_INACTIVE = "INACTIVE";
    public static final Set<String> SCHEDULE_STATUSES = Set.of(SCHEDULE_STATUS_ACTIVE,
            SCHEDULE_STATUS_PAUSED, SCHEDULE_STATUS_INACTIVE);

    private static final Map<String, Set<String>> SCHEDULE_TRANSITIONS = Map.of(
            SCHEDULE_STATUS_ACTIVE, Set.of(SCHEDULE_STATUS_PAUSED, SCHEDULE_STATUS_INACTIVE),
            SCHEDULE_STATUS_PAUSED, Set.of(SCHEDULE_STATUS_ACTIVE, SCHEDULE_STATUS_INACTIVE),
            SCHEDULE_STATUS_INACTIVE, Set.of(SCHEDULE_STATUS_ACTIVE));

    public static boolean canScheduleTransit(String from, String to) {
        return allowed(SCHEDULE_TRANSITIONS, from, to);
    }

    private static boolean allowed(Map<String, Set<String>> matrix, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = matrix.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int CODE_MAX_LEN = 64;
    public static final int NAME_MAX_LEN = 128;
    public static final int TIMEZONE_MAX_LEN = 64;
    public static final int EXPRESSION_MAX_LEN = 128;
    public static final int FILE_NAME_MAX_LEN = 255;
    public static final int JSON_MAX_LEN = 20000;
    public static final int ERROR_MESSAGE_MAX_LEN = 2000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final String DEFAULT_TIMEZONE = "Asia/Shanghai";

    public static final String DEFAULT_QUERY_PROFILE_CREATE_REASON = "新增用户报表查询方案";
    public static final String DEFAULT_QUERY_PROFILE_UPDATE_REASON = "修改用户报表查询方案";
    public static final String DEFAULT_QUERY_PROFILE_DEFAULT_REASON = "设置默认用户报表查询方案";
    public static final String DEFAULT_QUERY_PROFILE_STATUS_REASON = "变更用户报表查询方案状态";
    public static final String DEFAULT_RUN_CREATE_REASON = "创建报表运行记录";
    public static final String DEFAULT_RUN_START_REASON = "开始执行报表运行";
    public static final String DEFAULT_RUN_COMPLETE_REASON = "完成报表运行";
    public static final String DEFAULT_RUN_FAIL_REASON = "报表运行失败";
    public static final String DEFAULT_RUN_CANCEL_REASON = "取消报表运行";
    public static final String DEFAULT_RUN_FILE_CREATE_REASON = "绑定报表运行结果文件";
    public static final String DEFAULT_RUN_FILE_INVALIDATE_REASON = "停用报表运行结果文件";
    public static final String DEFAULT_EXPORT_CREATE_REASON = "创建报表导出任务";
    public static final String DEFAULT_EXPORT_START_REASON = "开始执行报表导出任务";
    public static final String DEFAULT_EXPORT_COMPLETE_REASON = "完成报表导出任务";
    public static final String DEFAULT_EXPORT_FAIL_REASON = "报表导出任务失败";
    public static final String DEFAULT_EXPORT_CANCEL_REASON = "取消报表导出任务";
    public static final String DEFAULT_EXPORT_EXPIRE_REASON = "标记报表导出任务过期";
    public static final String DEFAULT_SCHEDULE_CREATE_REASON = "新增报表定时运行计划";
    public static final String DEFAULT_SCHEDULE_UPDATE_REASON = "修改报表定时运行计划";
    public static final String DEFAULT_SCHEDULE_STATUS_REASON = "变更报表定时运行计划状态";
}
