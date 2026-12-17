package com.bory.gad.canteen.finance.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-07 批次7C 员工餐厅财务常量：餐厅日常费用、GAD-10 费用归集交接与营业日统计快照。
 *
 * <p>费用状态矩阵（仅 DRAFT 可编辑，expense_no 不可变，确认后金额不可变）：
 * <ul>
 *   <li>DRAFT →(confirm) CONFIRMED，或 cancel → CANCELLED；</li>
 *   <li>CONFIRMED →(cancel) CANCELLED；</li>
 *   <li>CANCELLED 终态；已归集/已冲销（gad10_collect_status=SYNCED/REVERSED）禁止作废。</li>
 * </ul>
 *
 * <p>归集协议（GAD-10 由财务管理承接，本批仅落交接协议，不实际调用 GAD-10）：
 * sync_key 固定 {@code GAD-CANTEEN-EXPENSE-{expenseId}}（同公司唯一）；
 * collect 仅允许费用 CONFIRMED 且归集状态 PENDING/FAILED，已有 PENDING/FAILED 交接记录复用并 attempt+1；
 * 成功回写仅 PENDING/FAILED 交接记录与 PENDING/FAILED 费用，冲销仅 SUCCESS/SYNCED 且冲销后禁止再次归集。
 */
public final class CanteenFinanceConstants {

    private CanteenFinanceConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_EXPENSE = "GAD_CANTEEN_EXPENSE";
    public static final String BIZ_EXPENSE_SYNC = "GAD_CANTEEN_EXPENSE_SYNC";
    public static final String BIZ_DAILY_STATISTICS = "GAD_CANTEEN_DAILY_STATISTICS";

    // ------------------------------------------------------------ 发号规则码（sys_number_rule.rule_code / business_type）
    public static final String NUMBER_EXPENSE = "GAD_CANTEEN_EXPENSE";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_STATUS_CHANGE = "STATUS_CHANGE";
    public static final String ACTION_SYNC_COLLECT = "SYNC_COLLECT";
    public static final String ACTION_SYNC_SUCCESS = "SYNC_SUCCESS";
    public static final String ACTION_SYNC_FAIL = "SYNC_FAIL";
    public static final String ACTION_SYNC_REVERSE = "SYNC_REVERSE";
    public static final String ACTION_GENERATE = "GENERATE";

    // ------------------------------------------------------------ 费用类型
    public static final String EXPENSE_TYPE_UTILITY = "UTILITY";
    public static final String EXPENSE_TYPE_CLEANING = "CLEANING";
    public static final String EXPENSE_TYPE_EQUIPMENT = "EQUIPMENT";
    public static final String EXPENSE_TYPE_SERVICE = "SERVICE";
    public static final String EXPENSE_TYPE_OTHER = "OTHER";
    public static final List<String> EXPENSE_TYPES = List.of(
            EXPENSE_TYPE_UTILITY, EXPENSE_TYPE_CLEANING, EXPENSE_TYPE_EQUIPMENT,
            EXPENSE_TYPE_SERVICE, EXPENSE_TYPE_OTHER);

    // ------------------------------------------------------------ 费用状态
    public static final String STATUS_DRAFT = "DRAFT";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final List<String> EXPENSE_STATUSES = List.of(
            STATUS_DRAFT, STATUS_CONFIRMED, STATUS_CANCELLED);
    /** 允许编辑的费用状态（确认后金额不可变、禁止编辑）。 */
    public static final List<String> EDITABLE_EXPENSE_STATUSES = List.of(STATUS_DRAFT);
    /** 允许作废的费用状态。 */
    public static final List<String> CANCELLABLE_EXPENSE_STATUSES = List.of(
            STATUS_DRAFT, STATUS_CONFIRMED);
    /** 允许发起/重试费用归集的费用状态。 */
    public static final List<String> SYNCABLE_EXPENSE_STATUSES = List.of(STATUS_CONFIRMED);

    private static final Map<String, Set<String>> EXPENSE_TRANSITIONS = Map.of(
            STATUS_DRAFT, Set.of(STATUS_CONFIRMED, STATUS_CANCELLED),
            STATUS_CONFIRMED, Set.of(STATUS_CANCELLED),
            STATUS_CANCELLED, Set.of());

    public static boolean canTransitExpenseStatus(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = EXPENSE_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isExpenseEditable(String status) {
        return status != null && EDITABLE_EXPENSE_STATUSES.contains(status);
    }

    // ------------------------------------------------------------ 费用 GAD-10 归集状态
    public static final String COLLECT_PENDING = "PENDING";
    public static final String COLLECT_SYNCED = "SYNCED";
    public static final String COLLECT_FAILED = "FAILED";
    public static final String COLLECT_REVERSED = "REVERSED";
    public static final List<String> COLLECT_STATUSES = List.of(
            COLLECT_PENDING, COLLECT_SYNCED, COLLECT_FAILED, COLLECT_REVERSED);
    /** 允许发起归集/重试/成功回写/失败回写的费用归集状态。 */
    public static final List<String> COLLECT_RETRYABLE_STATUSES = List.of(
            COLLECT_PENDING, COLLECT_FAILED);
    /** 允许作废的费用归集状态（已归集/已冲销禁止作废）。 */
    public static final List<String> COLLECT_CANCELLABLE_STATUSES = List.of(
            COLLECT_PENDING, COLLECT_FAILED);

    // ------------------------------------------------------------ 费用归集交接状态
    public static final String SYNC_STATUS_PENDING = "PENDING";
    public static final String SYNC_STATUS_SUCCESS = "SUCCESS";
    public static final String SYNC_STATUS_FAILED = "FAILED";
    public static final String SYNC_STATUS_REVERSED = "REVERSED";
    public static final List<String> SYNC_STATUSES = List.of(
            SYNC_STATUS_PENDING, SYNC_STATUS_SUCCESS, SYNC_STATUS_FAILED, SYNC_STATUS_REVERSED);
    /** 允许复用重试/成功回写/失败回写的交接状态。 */
    public static final List<String> SYNC_RETRYABLE_STATUSES = List.of(
            SYNC_STATUS_PENDING, SYNC_STATUS_FAILED);

    // ------------------------------------------------------------ 交接来源类型
    public static final String SOURCE_CANTEEN_EXPENSE = "CANTEEN_EXPENSE";
    public static final String SOURCE_MEAL_SUBSIDY = "MEAL_SUBSIDY";
    public static final String SOURCE_OTHER = "OTHER";
    public static final List<String> SOURCE_TYPES = List.of(
            SOURCE_CANTEEN_EXPENSE, SOURCE_MEAL_SUBSIDY, SOURCE_OTHER);

    // ------------------------------------------------------------ 归集协议
    public static final String SYNC_KEY_PREFIX = "GAD-CANTEEN-EXPENSE-";
    public static final String SYNC_TARGET_MODULE = "GAD-10";
    public static final String SYNC_SUCCESS_DEFAULT_MESSAGE = "SUCCESS";
    public static final String SYNC_REVERSE_PREFIX = "冲销：";

    // ------------------------------------------------------------ 统计快照审计状态
    public static final String SNAPSHOT_STATUS_GENERATED = "GENERATED";
    public static final String SNAPSHOT_STATUS_REFRESHED = "REFRESHED";

    // ------------------------------------------------------------ 长度与边界
    public static final int EXPENSE_NO_MAX_LEN = 64;
    public static final int EXPENSE_DESCRIPTION_MAX_LEN = 1000;
    public static final int CURRENCY_CODE_MAX_LEN = 8;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int RESULT_MESSAGE_MAX_LEN = 2000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int SNAPSHOT_MAX_LEN = 60000;
    public static final int QUANTITY_SCALE = 4;
    public static final int AMOUNT_SCALE = 2;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_EXPENSE_CREATE_REASON = "创建餐厅日常费用";
    public static final String DEFAULT_EXPENSE_UPDATE_REASON = "修改餐厅日常费用";
    public static final String DEFAULT_EXPENSE_CONFIRM_REASON = "确认餐厅日常费用";
    public static final String DEFAULT_EXPENSE_CANCEL_REASON = "作废餐厅日常费用";
    public static final String DEFAULT_SYNC_COLLECT_REASON = "发起餐厅费用归集交接";
    public static final String DEFAULT_SYNC_RECOLLECT_REASON = "重新发起餐厅费用归集交接";
    public static final String DEFAULT_SYNC_SUCCESS_REASON = "餐厅费用归集交接成功";
    public static final String DEFAULT_SYNC_FAIL_REASON = "餐厅费用归集交接失败";
    public static final String DEFAULT_SYNC_REVERSE_REASON = "冲销餐厅费用归集交接";
    public static final String DEFAULT_STATISTICS_GENERATE_REASON = "生成餐厅营业日统计快照";
}
