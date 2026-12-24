package com.bory.gad.dorm.daily.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-06 批次6E 宿舍日常管理常量：发号类型、枚举、状态机与默认原因。
 *
 * <p>访客登记状态矩阵：
 * <ul>
 *   <li>REGISTERED →(confirm) CONFIRMED / (reject) REJECTED / (cancel) CANCELLED；</li>
 *   <li>CONFIRMED →(arrive) ARRIVED / (reject) REJECTED / (cancel) CANCELLED；</li>
 *   <li>ARRIVED →(leave) LEFT；LEFT、REJECTED、CANCELLED 为终态。</li>
 * </ul>
 *
 * <p>公共区域使用状态矩阵：
 * <ul>
 *   <li>SUBMITTED →(confirm) CONFIRMED / (reject) REJECTED / (cancel) CANCELLED；</li>
 *   <li>CONFIRMED →(start) IN_USE / (reject) REJECTED / (cancel) CANCELLED；</li>
 *   <li>IN_USE →(complete) COMPLETED（使用中不可取消）；COMPLETED、REJECTED、CANCELLED 为终态。</li>
 * </ul>
 *
 * <p>业务异常状态矩阵：
 * <ul>
 *   <li>OPEN →(assign) PROCESSING；</li>
 *   <li>PROCESSING →(assign 重新指派) PROCESSING / (resolve) RESOLVED；</li>
 *   <li>RESOLVED →(verify) CLOSED；CLOSED 为终态。</li>
 * </ul>
 */
public final class DormDailyConstants {

    private DormDailyConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type）
    public static final String BIZ_VISITOR = "GAD_DORM_VISITOR";
    public static final String BIZ_COMMON_AREA = "GAD_DORM_COMMON_AREA";
    public static final String BIZ_EXCEPTION = "GAD_DORM_EXCEPTION";
    public static final String BIZ_STATISTICS = "GAD_DORM_STATISTICS";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.business_type）
    public static final String NUMBER_VISITOR = "GAD_DORM_VISITOR";
    public static final String NUMBER_COMMON_AREA = "GAD_DORM_COMMON_AREA";
    public static final String NUMBER_EXCEPTION = "GAD_DORM_EXCEPTION";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_ARRIVE = "ARRIVE";
    public static final String ACTION_LEAVE = "LEAVE";
    public static final String ACTION_START = "START";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_ASSIGN = "ASSIGN";
    public static final String ACTION_RESOLVE = "RESOLVE";
    public static final String ACTION_VERIFY = "VERIFY";
    public static final String ACTION_GENERATE = "GENERATE";

    // ------------------------------------------------------------ 访客登记状态
    public static final String VISITOR_STATUS_REGISTERED = "REGISTERED";
    public static final String VISITOR_STATUS_CONFIRMED = "CONFIRMED";
    public static final String VISITOR_STATUS_ARRIVED = "ARRIVED";
    public static final String VISITOR_STATUS_LEFT = "LEFT";
    public static final String VISITOR_STATUS_REJECTED = "REJECTED";
    public static final String VISITOR_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> VISITOR_STATUSES = List.of(
            VISITOR_STATUS_REGISTERED, VISITOR_STATUS_CONFIRMED, VISITOR_STATUS_ARRIVED,
            VISITOR_STATUS_LEFT, VISITOR_STATUS_REJECTED, VISITOR_STATUS_CANCELLED);
    public static final List<String> VISITOR_EDITABLE_STATUSES = List.of(VISITOR_STATUS_REGISTERED);
    public static final List<String> VISITOR_TERMINAL_STATUSES = List.of(
            VISITOR_STATUS_LEFT, VISITOR_STATUS_REJECTED, VISITOR_STATUS_CANCELLED);

    private static final Map<String, Set<String>> VISITOR_TRANSITIONS = Map.of(
            VISITOR_STATUS_REGISTERED, Set.of(VISITOR_STATUS_CONFIRMED, VISITOR_STATUS_REJECTED,
                    VISITOR_STATUS_CANCELLED),
            VISITOR_STATUS_CONFIRMED, Set.of(VISITOR_STATUS_ARRIVED, VISITOR_STATUS_REJECTED,
                    VISITOR_STATUS_CANCELLED),
            VISITOR_STATUS_ARRIVED, Set.of(VISITOR_STATUS_LEFT),
            VISITOR_STATUS_LEFT, Set.of(),
            VISITOR_STATUS_REJECTED, Set.of(),
            VISITOR_STATUS_CANCELLED, Set.of());

    // ------------------------------------------------------------ 公共区域使用状态
    public static final String AREA_STATUS_SUBMITTED = "SUBMITTED";
    public static final String AREA_STATUS_CONFIRMED = "CONFIRMED";
    public static final String AREA_STATUS_IN_USE = "IN_USE";
    public static final String AREA_STATUS_COMPLETED = "COMPLETED";
    public static final String AREA_STATUS_REJECTED = "REJECTED";
    public static final String AREA_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> AREA_STATUSES = List.of(
            AREA_STATUS_SUBMITTED, AREA_STATUS_CONFIRMED, AREA_STATUS_IN_USE,
            AREA_STATUS_COMPLETED, AREA_STATUS_REJECTED, AREA_STATUS_CANCELLED);
    public static final List<String> AREA_EDITABLE_STATUSES = List.of(AREA_STATUS_SUBMITTED);
    public static final List<String> AREA_TERMINAL_STATUSES = List.of(
            AREA_STATUS_COMPLETED, AREA_STATUS_REJECTED, AREA_STATUS_CANCELLED);
    /** 参与时段冲突判定的占用状态（SUBMITTED/CONFIRMED/IN_USE）。 */
    public static final List<String> AREA_CONFLICT_STATUSES = List.of(
            AREA_STATUS_SUBMITTED, AREA_STATUS_CONFIRMED, AREA_STATUS_IN_USE);

    private static final Map<String, Set<String>> AREA_TRANSITIONS = Map.of(
            AREA_STATUS_SUBMITTED, Set.of(AREA_STATUS_CONFIRMED, AREA_STATUS_REJECTED,
                    AREA_STATUS_CANCELLED),
            AREA_STATUS_CONFIRMED, Set.of(AREA_STATUS_IN_USE, AREA_STATUS_REJECTED,
                    AREA_STATUS_CANCELLED),
            AREA_STATUS_IN_USE, Set.of(AREA_STATUS_COMPLETED),
            AREA_STATUS_COMPLETED, Set.of(),
            AREA_STATUS_REJECTED, Set.of(),
            AREA_STATUS_CANCELLED, Set.of());

    // ------------------------------------------------------------ 业务异常类型
    public static final String EXCEPTION_TYPE_OVER_OCCUPANCY = "OVER_OCCUPANCY";
    public static final String EXCEPTION_TYPE_DAMAGE = "DAMAGE";
    public static final String EXCEPTION_TYPE_UNAUTHORIZED = "UNAUTHORIZED";
    public static final String EXCEPTION_TYPE_OVERDUE = "OVERDUE";
    public static final String EXCEPTION_TYPE_SAFETY = "SAFETY";
    public static final String EXCEPTION_TYPE_OTHER = "OTHER";
    public static final List<String> EXCEPTION_TYPES = List.of(
            EXCEPTION_TYPE_OVER_OCCUPANCY, EXCEPTION_TYPE_DAMAGE, EXCEPTION_TYPE_UNAUTHORIZED,
            EXCEPTION_TYPE_OVERDUE, EXCEPTION_TYPE_SAFETY, EXCEPTION_TYPE_OTHER);

    // ------------------------------------------------------------ 异常来源类型
    public static final String SOURCE_APPLICATION = "APPLICATION";
    public static final String SOURCE_ALLOCATION = "ALLOCATION";
    public static final String SOURCE_ROOM = "ROOM";
    public static final String SOURCE_MAINTENANCE = "MAINTENANCE";
    public static final String SOURCE_INSPECTION = "INSPECTION";
    public static final String SOURCE_FEE = "FEE";
    public static final String SOURCE_OTHER = "OTHER";
    public static final List<String> SOURCE_TYPES = List.of(
            SOURCE_APPLICATION, SOURCE_ALLOCATION, SOURCE_ROOM,
            SOURCE_MAINTENANCE, SOURCE_INSPECTION, SOURCE_FEE, SOURCE_OTHER);

    // ------------------------------------------------------------ 异常严重程度
    public static final String SEVERITY_LOW = "LOW";
    public static final String SEVERITY_MEDIUM = "MEDIUM";
    public static final String SEVERITY_HIGH = "HIGH";
    public static final String SEVERITY_CRITICAL = "CRITICAL";
    public static final List<String> SEVERITIES = List.of(
            SEVERITY_LOW, SEVERITY_MEDIUM, SEVERITY_HIGH, SEVERITY_CRITICAL);

    // ------------------------------------------------------------ 异常状态
    public static final String EXCEPTION_STATUS_OPEN = "OPEN";
    public static final String EXCEPTION_STATUS_PROCESSING = "PROCESSING";
    public static final String EXCEPTION_STATUS_RESOLVED = "RESOLVED";
    public static final String EXCEPTION_STATUS_CLOSED = "CLOSED";
    public static final List<String> EXCEPTION_STATUSES = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_PROCESSING,
            EXCEPTION_STATUS_RESOLVED, EXCEPTION_STATUS_CLOSED);
    public static final List<String> EXCEPTION_EDITABLE_STATUSES = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_PROCESSING);
    public static final List<String> EXCEPTION_TERMINAL_STATUSES = List.of(EXCEPTION_STATUS_CLOSED);

    private static final Map<String, Set<String>> EXCEPTION_TRANSITIONS = Map.of(
            EXCEPTION_STATUS_OPEN, Set.of(EXCEPTION_STATUS_PROCESSING),
            EXCEPTION_STATUS_PROCESSING, Set.of(EXCEPTION_STATUS_PROCESSING, EXCEPTION_STATUS_RESOLVED),
            EXCEPTION_STATUS_RESOLVED, Set.of(EXCEPTION_STATUS_CLOSED),
            EXCEPTION_STATUS_CLOSED, Set.of());

    // ------------------------------------------------------------ 统计快照审计状态
    public static final String SNAPSHOT_STATUS_GENERATED = "GENERATED";
    public static final String SNAPSHOT_STATUS_REFRESHED = "REFRESHED";

    // ------------------------------------------------------------ 状态机判定
    public static boolean canTransitVisitor(String from, String to) {
        return allowed(VISITOR_TRANSITIONS, from, to);
    }

    public static boolean canTransitArea(String from, String to) {
        return allowed(AREA_TRANSITIONS, from, to);
    }

    public static boolean canTransitException(String from, String to) {
        return allowed(EXCEPTION_TRANSITIONS, from, to);
    }

    public static boolean isVisitorEditable(String status) {
        return status != null && VISITOR_EDITABLE_STATUSES.contains(status);
    }

    public static boolean isAreaEditable(String status) {
        return status != null && AREA_EDITABLE_STATUSES.contains(status);
    }

    public static boolean isExceptionEditable(String status) {
        return status != null && EXCEPTION_EDITABLE_STATUSES.contains(status);
    }

    private static boolean allowed(Map<String, Set<String>> matrix, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = matrix.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int VISITOR_NAME_MAX_LEN = 128;
    public static final int MOBILE_MAX_LEN = 64;
    public static final int VISITOR_ORG_MAX_LEN = 255;
    public static final int RELATIONSHIP_MAX_LEN = 128;
    public static final int VISIT_REASON_MAX_LEN = 1000;
    public static final int AREA_NAME_MAX_LEN = 128;
    public static final int USAGE_PURPOSE_MAX_LEN = 1000;
    public static final int DESCRIPTION_MAX_LEN = 2000;
    public static final int RESOLUTION_MAX_LEN = 2000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int REMARK_MAX_LEN = 1000;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;
    public static final int OCCUPANCY_RATE_SCALE = 4;
    public static final int MONEY_SCALE = 2;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_VISITOR_CREATE_REASON = "创建宿舍访客登记";
    public static final String DEFAULT_VISITOR_UPDATE_REASON = "修改宿舍访客登记";
    public static final String DEFAULT_VISITOR_CONFIRM_REASON = "确认宿舍访客登记";
    public static final String DEFAULT_VISITOR_REJECT_REASON = "拒绝宿舍访客登记";
    public static final String DEFAULT_VISITOR_CANCEL_REASON = "取消宿舍访客登记";
    public static final String DEFAULT_VISITOR_ARRIVE_REASON = "登记访客到达";
    public static final String DEFAULT_VISITOR_LEAVE_REASON = "登记访客离开";

    public static final String DEFAULT_AREA_CREATE_REASON = "创建公共区域使用记录";
    public static final String DEFAULT_AREA_UPDATE_REASON = "修改公共区域使用记录";
    public static final String DEFAULT_AREA_CONFIRM_REASON = "确认公共区域使用记录";
    public static final String DEFAULT_AREA_REJECT_REASON = "拒绝公共区域使用记录";
    public static final String DEFAULT_AREA_CANCEL_REASON = "取消公共区域使用记录";
    public static final String DEFAULT_AREA_START_REASON = "开始使用公共区域";
    public static final String DEFAULT_AREA_COMPLETE_REASON = "完成公共区域使用";

    public static final String DEFAULT_EXCEPTION_CREATE_REASON = "创建宿舍业务异常记录";
    public static final String DEFAULT_EXCEPTION_UPDATE_REASON = "修改宿舍业务异常记录";
    public static final String DEFAULT_EXCEPTION_ASSIGN_REASON = "指派宿舍业务异常处理责任人";
    public static final String DEFAULT_EXCEPTION_RESOLVE_REASON = "解决宿舍业务异常";
    public static final String DEFAULT_EXCEPTION_VERIFY_REASON = "复核关闭宿舍业务异常";

    public static final String DEFAULT_SNAPSHOT_GENERATE_REASON = "生成宿舍统计快照";
}
