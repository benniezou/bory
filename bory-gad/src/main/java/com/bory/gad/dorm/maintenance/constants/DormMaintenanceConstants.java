package com.bory.gad.dorm.maintenance.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-06 批次6C 宿舍维修常量：发号类型、枚举、状态机与默认原因。
 *
 * <p>维修单状态矩阵：
 * <ul>
 *   <li>REPORTED →(assign) ASSIGNED，或 cancel → CANCELLED；</li>
 *   <li>ASSIGNED →(start) IN_PROGRESS，可 assign 重新指派（状态保持 ASSIGNED），或 cancel → CANCELLED；</li>
 *   <li>IN_PROGRESS →(complete) COMPLETED，或 cancel → CANCELLED；</li>
 *   <li>COMPLETED →(verify PASSED) VERIFIED / (verify FAILED) IN_PROGRESS 返工，或 cancel → CANCELLED；</li>
 *   <li>VERIFIED、CANCELLED 为终态。</li>
 * </ul>
 *
 * <p>费用明细仅在维修单 REPORTED/ASSIGNED/IN_PROGRESS 状态允许维护（COMPLETED 后禁止）。
 */
public final class DormMaintenanceConstants {

    private DormMaintenanceConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_MAINTENANCE = "GAD_DORM_MAINTENANCE";
    public static final String BIZ_MAINTENANCE_LINE = "GAD_DORM_MAINTENANCE_LINE";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.business_type）
    public static final String NUMBER_MAINTENANCE = "GAD_DORM_MAINTENANCE";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_ASSIGN = "ASSIGN";
    public static final String ACTION_START = "START";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_VERIFY = "VERIFY";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_REPLACE = "REPLACE";

    // ------------------------------------------------------------ 维修类型
    public static final String TYPE_ELECTRIC = "ELECTRIC";
    public static final String TYPE_WATER = "WATER";
    public static final String TYPE_FURNITURE = "FURNITURE";
    public static final String TYPE_NETWORK = "NETWORK";
    public static final String TYPE_BUILDING = "BUILDING";
    public static final String TYPE_OTHER = "OTHER";
    public static final List<String> MAINTENANCE_TYPES = List.of(
            TYPE_ELECTRIC, TYPE_WATER, TYPE_FURNITURE, TYPE_NETWORK, TYPE_BUILDING, TYPE_OTHER);

    // ------------------------------------------------------------ 优先级
    public static final String PRIORITY_LOW = "LOW";
    public static final String PRIORITY_NORMAL = "NORMAL";
    public static final String PRIORITY_HIGH = "HIGH";
    public static final String PRIORITY_URGENT = "URGENT";
    public static final List<String> PRIORITIES = List.of(
            PRIORITY_LOW, PRIORITY_NORMAL, PRIORITY_HIGH, PRIORITY_URGENT);

    // ------------------------------------------------------------ 维修单状态
    public static final String STATUS_REPORTED = "REPORTED";
    public static final String STATUS_ASSIGNED = "ASSIGNED";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_VERIFIED = "VERIFIED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final List<String> STATUSES = List.of(
            STATUS_REPORTED, STATUS_ASSIGNED, STATUS_IN_PROGRESS,
            STATUS_COMPLETED, STATUS_VERIFIED, STATUS_CANCELLED);
    /** 允许编辑基础信息与维护费用明细的状态。 */
    public static final List<String> EDITABLE_STATUSES = List.of(
            STATUS_REPORTED, STATUS_ASSIGNED, STATUS_IN_PROGRESS);
    public static final List<String> TERMINAL_STATUSES = List.of(STATUS_VERIFIED, STATUS_CANCELLED);

    // ------------------------------------------------------------ 验收结果
    public static final String VERIFY_PASSED = "PASSED";
    public static final String VERIFY_FAILED = "FAILED";
    public static final List<String> VERIFICATION_RESULTS = List.of(VERIFY_PASSED, VERIFY_FAILED);

    // ------------------------------------------------------------ 费用明细类型
    public static final String LINE_TYPE_MATERIAL = "MATERIAL";
    public static final String LINE_TYPE_LABOR = "LABOR";
    public static final String LINE_TYPE_SERVICE = "SERVICE";
    public static final String LINE_TYPE_OTHER = "OTHER";
    public static final List<String> LINE_TYPES = List.of(
            LINE_TYPE_MATERIAL, LINE_TYPE_LABOR, LINE_TYPE_SERVICE, LINE_TYPE_OTHER);

    // ------------------------------------------------------------ 状态流转矩阵
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            STATUS_REPORTED, Set.of(STATUS_ASSIGNED, STATUS_CANCELLED),
            STATUS_ASSIGNED, Set.of(STATUS_IN_PROGRESS, STATUS_CANCELLED),
            STATUS_IN_PROGRESS, Set.of(STATUS_COMPLETED, STATUS_CANCELLED),
            STATUS_COMPLETED, Set.of(STATUS_VERIFIED, STATUS_IN_PROGRESS, STATUS_CANCELLED),
            STATUS_VERIFIED, Set.of(),
            STATUS_CANCELLED, Set.of());

    public static boolean canTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isEditable(String status) {
        return status != null && EDITABLE_STATUSES.contains(status);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int PROBLEM_DESC_MAX_LEN = 2000;
    public static final int RESULT_MAX_LEN = 2000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int APPLICANT_NAME_MAX_LEN = 128;
    public static final int ITEM_NAME_MAX_LEN = 255;
    public static final int SPECIFICATION_MAX_LEN = 500;
    public static final int UNIT_CODE_MAX_LEN = 32;
    public static final int LINE_REMARK_MAX_LEN = 500;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_CREATE_REASON = "创建宿舍维修单";
    public static final String DEFAULT_UPDATE_REASON = "修改宿舍维修单";
    public static final String DEFAULT_ASSIGN_REASON = "指派宿舍维修责任人";
    public static final String DEFAULT_START_REASON = "开始宿舍维修";
    public static final String DEFAULT_COMPLETE_REASON = "完成宿舍维修";
    public static final String DEFAULT_VERIFY_REASON = "验收宿舍维修";
    public static final String DEFAULT_CANCEL_REASON = "取消宿舍维修单";
    public static final String DEFAULT_LINE_ADD_REASON = "新增宿舍维修费用明细";
    public static final String DEFAULT_LINE_UPDATE_REASON = "修改宿舍维修费用明细";
    public static final String DEFAULT_LINE_DELETE_REASON = "删除宿舍维修费用明细";
    public static final String DEFAULT_LINE_REPLACE_REASON = "整体替换宿舍维修费用明细";
}
