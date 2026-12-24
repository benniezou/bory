package com.bory.gad.dorm.inspection.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-06 批次6C 宿舍检查与整改常量。
 *
 * <p>检查计划状态机：DRAFT→ACTIVE/CLOSED，ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→CLOSED，CLOSED 终态。
 * <p>检查记录状态机：DRAFT→COMPLETED→VERIFIED；DRAFT/COMPLETED→CANCELLED；VERIFIED/CANCELLED 终态。
 * <p>整改任务状态机：OPEN→IN_PROGRESS/OVERDUE/COMPLETED/CANCELLED；
 * IN_PROGRESS→OVERDUE/COMPLETED/CANCELLED；OVERDUE→IN_PROGRESS/COMPLETED/CANCELLED；
 * COMPLETED→VERIFIED；VERIFIED/CANCELLED 终态。
 */
public final class DormInspectionConstants {

    private DormInspectionConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_INSPECTION_PLAN = "GAD_DORM_INSPECTION_PLAN";
    public static final String BIZ_INSPECTION_ITEM = "GAD_DORM_INSPECTION_ITEM";
    public static final String BIZ_INSPECTION = "GAD_DORM_INSPECTION";
    public static final String BIZ_INSPECTION_RESULT = "GAD_DORM_INSPECTION_RESULT";
    public static final String BIZ_RECTIFICATION = "GAD_DORM_RECTIFICATION";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.business_type）
    public static final String NUMBER_PLAN = "GAD_DORM_INSPECTION_PLAN";
    public static final String NUMBER_INSPECTION = "GAD_DORM_INSPECTION";
    public static final String NUMBER_RECTIFICATION = "GAD_DORM_RECTIFICATION";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS_CHANGE";
    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_REPLACE = "REPLACE";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_VERIFY = "VERIFY";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_START = "START";
    public static final String ACTION_MARK_OVERDUE = "MARK_OVERDUE";
    public static final String ACTION_RESUME = "RESUME";

    // ------------------------------------------------------------ 检查范围
    public static final String SCOPE_BUILDING = "BUILDING";
    public static final String SCOPE_FLOOR = "FLOOR";
    public static final String SCOPE_ROOM = "ROOM";
    public static final String SCOPE_ALL = "ALL";
    public static final List<String> INSPECTION_SCOPES = List.of(
            SCOPE_BUILDING, SCOPE_FLOOR, SCOPE_ROOM, SCOPE_ALL);

    // ------------------------------------------------------------ 检查类型
    public static final String TYPE_HYGIENE = "HYGIENE";
    public static final String TYPE_SAFETY = "SAFETY";
    public static final String TYPE_FACILITY = "FACILITY";
    public static final String TYPE_COMPREHENSIVE = "COMPREHENSIVE";
    public static final List<String> INSPECTION_TYPES = List.of(
            TYPE_HYGIENE, TYPE_SAFETY, TYPE_FACILITY, TYPE_COMPREHENSIVE);

    // ------------------------------------------------------------ 检查频次
    public static final String FREQUENCY_DAILY = "DAILY";
    public static final String FREQUENCY_WEEKLY = "WEEKLY";
    public static final String FREQUENCY_MONTHLY = "MONTHLY";
    public static final String FREQUENCY_QUARTERLY = "QUARTERLY";
    public static final String FREQUENCY_YEARLY = "YEARLY";
    public static final String FREQUENCY_ONCE = "ONCE";
    public static final List<String> FREQUENCY_TYPES = List.of(
            FREQUENCY_DAILY, FREQUENCY_WEEKLY, FREQUENCY_MONTHLY,
            FREQUENCY_QUARTERLY, FREQUENCY_YEARLY, FREQUENCY_ONCE);

    // ------------------------------------------------------------ 检查计划状态
    public static final String PLAN_STATUS_DRAFT = "DRAFT";
    public static final String PLAN_STATUS_ACTIVE = "ACTIVE";
    public static final String PLAN_STATUS_SUSPENDED = "SUSPENDED";
    public static final String PLAN_STATUS_CLOSED = "CLOSED";
    public static final List<String> PLAN_STATUSES = List.of(
            PLAN_STATUS_DRAFT, PLAN_STATUS_ACTIVE, PLAN_STATUS_SUSPENDED, PLAN_STATUS_CLOSED);
    public static final List<String> PLAN_INITIAL_STATUSES = List.of(PLAN_STATUS_DRAFT, PLAN_STATUS_ACTIVE);

    // ------------------------------------------------------------ 检查项目分类/状态/标记
    public static final String CATEGORY_HYGIENE = "HYGIENE";
    public static final String CATEGORY_SAFETY = "SAFETY";
    public static final String CATEGORY_FACILITY = "FACILITY";
    public static final String CATEGORY_ORDER = "ORDER";
    public static final String CATEGORY_OTHER = "OTHER";
    public static final List<String> ITEM_CATEGORIES = List.of(
            CATEGORY_HYGIENE, CATEGORY_SAFETY, CATEGORY_FACILITY, CATEGORY_ORDER, CATEGORY_OTHER);

    public static final String ACTIVE_STATUS_ACTIVE = "ACTIVE";
    public static final String ACTIVE_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> ACTIVE_INACTIVE_STATUSES = List.of(
            ACTIVE_STATUS_ACTIVE, ACTIVE_STATUS_INACTIVE);

    public static final int FLAG_NO = 0;
    public static final int FLAG_YES = 1;

    // ------------------------------------------------------------ 检查记录状态
    public static final String INSPECTION_STATUS_DRAFT = "DRAFT";
    public static final String INSPECTION_STATUS_COMPLETED = "COMPLETED";
    public static final String INSPECTION_STATUS_VERIFIED = "VERIFIED";
    public static final String INSPECTION_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> INSPECTION_STATUSES = List.of(
            INSPECTION_STATUS_DRAFT, INSPECTION_STATUS_COMPLETED,
            INSPECTION_STATUS_VERIFIED, INSPECTION_STATUS_CANCELLED);

    // ------------------------------------------------------------ 检查结果汇总
    public static final String INSPECTION_RESULT_PENDING = "PENDING";
    public static final String INSPECTION_RESULT_PASSED = "PASSED";
    public static final String INSPECTION_RESULT_FAILED = "FAILED";
    public static final String INSPECTION_RESULT_RECTIFICATION = "RECTIFICATION";
    public static final List<String> INSPECTION_RESULTS = List.of(
            INSPECTION_RESULT_PENDING, INSPECTION_RESULT_PASSED,
            INSPECTION_RESULT_FAILED, INSPECTION_RESULT_RECTIFICATION);

    // ------------------------------------------------------------ 检查项目结果值
    public static final String RESULT_VALUE_PASS = "PASS";
    public static final String RESULT_VALUE_FAIL = "FAIL";
    public static final String RESULT_VALUE_NA = "NA";
    public static final List<String> RESULT_VALUES = List.of(
            RESULT_VALUE_PASS, RESULT_VALUE_FAIL, RESULT_VALUE_NA);

    // ------------------------------------------------------------ 整改任务状态
    public static final String RECTIFICATION_STATUS_OPEN = "OPEN";
    public static final String RECTIFICATION_STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String RECTIFICATION_STATUS_OVERDUE = "OVERDUE";
    public static final String RECTIFICATION_STATUS_COMPLETED = "COMPLETED";
    public static final String RECTIFICATION_STATUS_VERIFIED = "VERIFIED";
    public static final String RECTIFICATION_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> RECTIFICATION_STATUSES = List.of(
            RECTIFICATION_STATUS_OPEN, RECTIFICATION_STATUS_IN_PROGRESS,
            RECTIFICATION_STATUS_OVERDUE, RECTIFICATION_STATUS_COMPLETED,
            RECTIFICATION_STATUS_VERIFIED, RECTIFICATION_STATUS_CANCELLED);
    /** 允许编辑整改任务基础信息的状态。 */
    public static final List<String> RECTIFICATION_EDITABLE_STATUSES = List.of(
            RECTIFICATION_STATUS_OPEN, RECTIFICATION_STATUS_IN_PROGRESS, RECTIFICATION_STATUS_OVERDUE);

    // ------------------------------------------------------------ 状态流转矩阵
    private static final Map<String, Set<String>> PLAN_TRANSITIONS = Map.of(
            PLAN_STATUS_DRAFT, Set.of(PLAN_STATUS_ACTIVE, PLAN_STATUS_CLOSED),
            PLAN_STATUS_ACTIVE, Set.of(PLAN_STATUS_SUSPENDED, PLAN_STATUS_CLOSED),
            PLAN_STATUS_SUSPENDED, Set.of(PLAN_STATUS_ACTIVE, PLAN_STATUS_CLOSED),
            PLAN_STATUS_CLOSED, Set.of());

    private static final Map<String, Set<String>> INSPECTION_TRANSITIONS = Map.of(
            INSPECTION_STATUS_DRAFT, Set.of(INSPECTION_STATUS_COMPLETED, INSPECTION_STATUS_CANCELLED),
            INSPECTION_STATUS_COMPLETED, Set.of(INSPECTION_STATUS_VERIFIED, INSPECTION_STATUS_CANCELLED),
            INSPECTION_STATUS_VERIFIED, Set.of(),
            INSPECTION_STATUS_CANCELLED, Set.of());

    private static final Map<String, Set<String>> RECTIFICATION_TRANSITIONS = Map.of(
            RECTIFICATION_STATUS_OPEN, Set.of(RECTIFICATION_STATUS_IN_PROGRESS,
                    RECTIFICATION_STATUS_OVERDUE, RECTIFICATION_STATUS_COMPLETED,
                    RECTIFICATION_STATUS_CANCELLED),
            RECTIFICATION_STATUS_IN_PROGRESS, Set.of(RECTIFICATION_STATUS_OVERDUE,
                    RECTIFICATION_STATUS_COMPLETED, RECTIFICATION_STATUS_CANCELLED),
            RECTIFICATION_STATUS_OVERDUE, Set.of(RECTIFICATION_STATUS_IN_PROGRESS,
                    RECTIFICATION_STATUS_COMPLETED, RECTIFICATION_STATUS_CANCELLED),
            RECTIFICATION_STATUS_COMPLETED, Set.of(RECTIFICATION_STATUS_VERIFIED),
            RECTIFICATION_STATUS_VERIFIED, Set.of(),
            RECTIFICATION_STATUS_CANCELLED, Set.of());

    public static boolean canTransitPlan(String from, String to) {
        return canTransit(PLAN_TRANSITIONS, from, to);
    }

    public static boolean canTransitInspection(String from, String to) {
        return canTransit(INSPECTION_TRANSITIONS, from, to);
    }

    public static boolean canTransitRectification(String from, String to) {
        return canTransit(RECTIFICATION_TRANSITIONS, from, to);
    }

    private static boolean canTransit(Map<String, Set<String>> transitions, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = transitions.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int PLAN_NAME_MAX_LEN = 255;
    public static final int PLAN_REMARK_MAX_LEN = 1000;
    public static final int ITEM_CODE_MAX_LEN = 64;
    public static final int ITEM_NAME_MAX_LEN = 128;
    public static final int CHECK_DESC_MAX_LEN = 1000;
    public static final int OVERALL_REMARK_MAX_LEN = 2000;
    public static final int FINDING_DESC_MAX_LEN = 2000;
    public static final int ISSUE_DESC_MAX_LEN = 2000;
    public static final int CORRECTIVE_ACTION_MAX_LEN = 2000;
    public static final int COMPLETION_NOTE_MAX_LEN = 2000;
    public static final int REASON_MAX_LEN = 1000;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_PLAN_CREATE_REASON = "创建宿舍检查计划";
    public static final String DEFAULT_PLAN_UPDATE_REASON = "修改宿舍检查计划";
    public static final String DEFAULT_PLAN_STATUS_REASON = "变更宿舍检查计划状态";
    public static final String DEFAULT_ITEM_CREATE_REASON = "新增宿舍检查项目";
    public static final String DEFAULT_ITEM_UPDATE_REASON = "修改宿舍检查项目";
    public static final String DEFAULT_ITEM_DELETE_REASON = "删除宿舍检查项目";
    public static final String DEFAULT_ITEM_STATUS_REASON = "变更宿舍检查项目状态";
    public static final String DEFAULT_INSPECTION_CREATE_REASON = "创建宿舍检查记录";
    public static final String DEFAULT_INSPECTION_UPDATE_REASON = "修改宿舍检查记录";
    public static final String DEFAULT_INSPECTION_COMPLETE_REASON = "完成宿舍检查";
    public static final String DEFAULT_INSPECTION_VERIFY_REASON = "复核宿舍检查记录";
    public static final String DEFAULT_INSPECTION_CANCEL_REASON = "取消宿舍检查记录";
    public static final String DEFAULT_RESULT_ADD_REASON = "新增宿舍检查结果明细";
    public static final String DEFAULT_RESULT_UPDATE_REASON = "修改宿舍检查结果明细";
    public static final String DEFAULT_RESULT_DELETE_REASON = "删除宿舍检查结果明细";
    public static final String DEFAULT_RESULT_REPLACE_REASON = "整体替换宿舍检查结果明细";
    public static final String DEFAULT_RECTIFICATION_CREATE_REASON = "创建宿舍整改任务";
    public static final String DEFAULT_RECTIFICATION_UPDATE_REASON = "修改宿舍整改任务";
    public static final String DEFAULT_RECTIFICATION_START_REASON = "开始处理宿舍整改任务";
    public static final String DEFAULT_RECTIFICATION_MARK_OVERDUE_REASON = "标记宿舍整改任务逾期";
    public static final String DEFAULT_RECTIFICATION_RESUME_REASON = "恢复处理宿舍整改任务";
    public static final String DEFAULT_RECTIFICATION_COMPLETE_REASON = "完成宿舍整改任务";
    public static final String DEFAULT_RECTIFICATION_VERIFY_REASON = "验收宿舍整改任务";
    public static final String DEFAULT_RECTIFICATION_CANCEL_REASON = "取消宿舍整改任务";
    public static final String AUTO_RECTIFICATION_CORRECTIVE_ACTION = "请按期完成整改";
    public static final String AUTO_RECTIFICATION_REASON = "检查完成自动生成整改任务";
}
