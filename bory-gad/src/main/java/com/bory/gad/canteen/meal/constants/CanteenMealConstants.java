package com.bory.gad.canteen.meal.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-07 批次7B 员工餐饮补贴、就餐记录、冲销与导入批次常量。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>补贴标准：DRAFT→ACTIVE/INACTIVE，ACTIVE↔INACTIVE；仅 DRAFT 可编辑；</li>
 *   <li>员工补贴资格：ACTIVE↔SUSPENDED，ACTIVE/SUSPENDED→EXPIRED/REVOKED，EXPIRED/REVOKED 终态；</li>
 *   <li>就餐记录：NORMAL→REVERSED（由冲销驱动）/VOID，REVERSED/VOID 终态，禁止物理删除；</li>
 *   <li>冲销记录：默认 CONFIRMED（确认即生效并驱动就餐记录 REVERSED），DRAFT/CANCELLED 仅作模型守卫；</li>
 *   <li>导入批次：UPLOADED→PRECHECKED→CONFIRMED→PROCESSING→COMPLETED/FAILED，
 *       UPLOADED/PRECHECKED→CANCELLED，COMPLETED/FAILED/CANCELLED 终态；</li>
 *   <li>导入明细：PENDING→VALID/INVALID，VALID→IMPORTED/SKIPPED，INVALID 允许预检重算。</li>
 * </ul>
 */
public final class CanteenMealConstants {

    private CanteenMealConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type）
    public static final String BIZ_SUBSIDY_RULE = "GAD_CANTEEN_SUBSIDY_RULE";
    public static final String BIZ_EMPLOYEE_SUBSIDY = "GAD_CANTEEN_EMPLOYEE_SUBSIDY";
    public static final String BIZ_MEAL_RECORD = "GAD_CANTEEN_MEAL_RECORD";
    public static final String BIZ_MEAL_RECORD_LINE = "GAD_CANTEEN_MEAL_RECORD_LINE";
    public static final String BIZ_MEAL_REVERSAL = "GAD_CANTEEN_MEAL_REVERSAL";
    public static final String BIZ_MEAL_IMPORT_BATCH = "GAD_CANTEEN_MEAL_IMPORT_BATCH";
    public static final String BIZ_MEAL_IMPORT_LINE = "GAD_CANTEEN_MEAL_IMPORT_LINE";

    // ------------------------------------------------------------ 编号规则码（sys_number_rule.rule_code）
    public static final String RULE_MEAL_RECORD = "GAD_CANTEEN_MEAL_RECORD";
    public static final String RULE_MEAL_REVERSAL = "GAD_CANTEEN_MEAL_REVERSAL";
    public static final String RULE_MEAL_IMPORT = "GAD_CANTEEN_MEAL_IMPORT";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS = "STATUS_CHANGE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_VOID = "VOID";
    public static final String ACTION_REVERSE = "REVERSE";
    public static final String ACTION_PRECHECK = "PRECHECK";
    public static final String ACTION_PROCESS = "PROCESS";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_FAIL = "FAIL";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_REPLACE = "REPLACE";

    // ------------------------------------------------------------ 补贴标准状态
    public static final String RULE_STATUS_DRAFT = "DRAFT";
    public static final String RULE_STATUS_ACTIVE = "ACTIVE";
    public static final String RULE_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> RULE_STATUSES = List.of(
            RULE_STATUS_DRAFT, RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE);

    // ------------------------------------------------------------ 补贴方式
    public static final String METHOD_FIXED_AMOUNT = "FIXED_AMOUNT";
    public static final String METHOD_RATE = "RATE";
    public static final String METHOD_FULL_SUBSIDY = "FULL_SUBSIDY";
    public static final List<String> SUBSIDY_METHODS = List.of(
            METHOD_FIXED_AMOUNT, METHOD_RATE, METHOD_FULL_SUBSIDY);

    // ------------------------------------------------------------ 员工补贴资格状态 / 来源
    public static final String EMP_SUBSIDY_ACTIVE = "ACTIVE";
    public static final String EMP_SUBSIDY_SUSPENDED = "SUSPENDED";
    public static final String EMP_SUBSIDY_EXPIRED = "EXPIRED";
    public static final String EMP_SUBSIDY_REVOKED = "REVOKED";
    public static final List<String> EMP_SUBSIDY_STATUSES = List.of(
            EMP_SUBSIDY_ACTIVE, EMP_SUBSIDY_SUSPENDED, EMP_SUBSIDY_EXPIRED, EMP_SUBSIDY_REVOKED);

    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_HR_EVENT = "HR_EVENT";
    public static final String SOURCE_IMPORT = "IMPORT";
    public static final List<String> SOURCE_TYPES = List.of(SOURCE_MANUAL, SOURCE_HR_EVENT, SOURCE_IMPORT);

    // ------------------------------------------------------------ 就餐记录
    public static final String DINER_EMPLOYEE = "EMPLOYEE";
    public static final String DINER_VISITOR = "VISITOR";
    public static final String DINER_CONTRACTOR = "CONTRACTOR";
    public static final String DINER_OTHER = "OTHER";
    public static final List<String> DINER_TYPES = List.of(
            DINER_EMPLOYEE, DINER_VISITOR, DINER_CONTRACTOR, DINER_OTHER);

    public static final String MEAL_METHOD_DINE_IN = "DINE_IN";
    public static final String MEAL_METHOD_TAKEAWAY = "TAKEAWAY";
    public static final List<String> MEAL_METHODS = List.of(MEAL_METHOD_DINE_IN, MEAL_METHOD_TAKEAWAY);

    public static final String RECORD_SOURCE_MANUAL = "MANUAL";
    public static final String RECORD_SOURCE_DEVICE = "DEVICE";
    public static final String RECORD_SOURCE_IMPORT = "IMPORT";
    public static final String RECORD_SOURCE_API = "API";
    public static final List<String> RECORD_SOURCES = List.of(
            RECORD_SOURCE_MANUAL, RECORD_SOURCE_DEVICE, RECORD_SOURCE_IMPORT, RECORD_SOURCE_API);
    /** 外部消费流水必填的来源（防重复消费）。 */
    public static final List<String> EXTERNAL_REQUIRED_SOURCES = List.of(
            RECORD_SOURCE_DEVICE, RECORD_SOURCE_IMPORT, RECORD_SOURCE_API);

    public static final String RECORD_STATUS_NORMAL = "NORMAL";
    public static final String RECORD_STATUS_REVERSED = "REVERSED";
    public static final String RECORD_STATUS_VOID = "VOID";
    public static final List<String> RECORD_STATUSES = List.of(
            RECORD_STATUS_NORMAL, RECORD_STATUS_REVERSED, RECORD_STATUS_VOID);

    public static final String PAYMENT_CASH = "CASH";
    public static final String PAYMENT_CARD = "CARD";
    public static final String PAYMENT_ACCOUNT = "ACCOUNT";
    public static final String PAYMENT_OTHER = "OTHER";
    public static final List<String> PAYMENT_METHODS = List.of(
            PAYMENT_CASH, PAYMENT_CARD, PAYMENT_ACCOUNT, PAYMENT_OTHER);

    // ------------------------------------------------------------ 冲销记录
    public static final String REVERSAL_STATUS_DRAFT = "DRAFT";
    public static final String REVERSAL_STATUS_CONFIRMED = "CONFIRMED";
    public static final String REVERSAL_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> REVERSAL_STATUSES = List.of(
            REVERSAL_STATUS_DRAFT, REVERSAL_STATUS_CONFIRMED, REVERSAL_STATUS_CANCELLED);

    // ------------------------------------------------------------ 导入批次
    public static final String IMPORT_BATCH_UPLOADED = "UPLOADED";
    public static final String IMPORT_BATCH_PRECHECKED = "PRECHECKED";
    public static final String IMPORT_BATCH_CONFIRMED = "CONFIRMED";
    public static final String IMPORT_BATCH_PROCESSING = "PROCESSING";
    public static final String IMPORT_BATCH_COMPLETED = "COMPLETED";
    public static final String IMPORT_BATCH_FAILED = "FAILED";
    public static final String IMPORT_BATCH_CANCELLED = "CANCELLED";
    public static final List<String> IMPORT_BATCH_STATUSES = List.of(
            IMPORT_BATCH_UPLOADED, IMPORT_BATCH_PRECHECKED, IMPORT_BATCH_CONFIRMED,
            IMPORT_BATCH_PROCESSING, IMPORT_BATCH_COMPLETED, IMPORT_BATCH_FAILED,
            IMPORT_BATCH_CANCELLED);

    // ------------------------------------------------------------ 导入明细
    public static final String IMPORT_LINE_PENDING = "PENDING";
    public static final String IMPORT_LINE_VALID = "VALID";
    public static final String IMPORT_LINE_INVALID = "INVALID";
    public static final String IMPORT_LINE_IMPORTED = "IMPORTED";
    public static final String IMPORT_LINE_SKIPPED = "SKIPPED";
    public static final List<String> IMPORT_LINE_STATUSES = List.of(
            IMPORT_LINE_PENDING, IMPORT_LINE_VALID, IMPORT_LINE_INVALID,
            IMPORT_LINE_IMPORTED, IMPORT_LINE_SKIPPED);

    // ------------------------------------------------------------ 补贴计算快照标记
    public static final String ELIGIBILITY_REQUIRED = "NOT_REQUIRED";
    public static final String ELIGIBILITY_NOT_CONFIGURED = "NOT_CONFIGURED";
    public static final String ELIGIBILITY_ACTIVE = "ACTIVE";
    public static final String QUALIFICATION_NONE = "NONE";
    public static final String QUALIFICATION_ACTIVE = "ACTIVE";
    public static final String QUALIFICATION_RULE_UNAVAILABLE = "RULE_UNAVAILABLE";

    // ------------------------------------------------------------ 状态流转矩阵
    private static final Map<String, Set<String>> SUBSIDY_RULE_TRANSITIONS = Map.of(
            RULE_STATUS_DRAFT, Set.of(RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE),
            RULE_STATUS_ACTIVE, Set.of(RULE_STATUS_INACTIVE),
            RULE_STATUS_INACTIVE, Set.of(RULE_STATUS_ACTIVE));

    private static final Map<String, Set<String>> EMP_SUBSIDY_TRANSITIONS = Map.of(
            EMP_SUBSIDY_ACTIVE, Set.of(EMP_SUBSIDY_SUSPENDED, EMP_SUBSIDY_EXPIRED,
                    EMP_SUBSIDY_REVOKED),
            EMP_SUBSIDY_SUSPENDED, Set.of(EMP_SUBSIDY_ACTIVE, EMP_SUBSIDY_EXPIRED,
                    EMP_SUBSIDY_REVOKED),
            EMP_SUBSIDY_EXPIRED, Set.of(),
            EMP_SUBSIDY_REVOKED, Set.of());

    private static final Map<String, Set<String>> RECORD_STATUS_TRANSITIONS = Map.of(
            RECORD_STATUS_NORMAL, Set.of(RECORD_STATUS_REVERSED, RECORD_STATUS_VOID),
            RECORD_STATUS_REVERSED, Set.of(),
            RECORD_STATUS_VOID, Set.of());

    private static final Map<String, Set<String>> REVERSAL_STATUS_TRANSITIONS = Map.of(
            REVERSAL_STATUS_DRAFT, Set.of(REVERSAL_STATUS_CONFIRMED, REVERSAL_STATUS_CANCELLED),
            REVERSAL_STATUS_CONFIRMED, Set.of(),
            REVERSAL_STATUS_CANCELLED, Set.of());

    private static final Map<String, Set<String>> IMPORT_BATCH_TRANSITIONS = Map.of(
            IMPORT_BATCH_UPLOADED, Set.of(IMPORT_BATCH_PRECHECKED, IMPORT_BATCH_CANCELLED),
            IMPORT_BATCH_PRECHECKED, Set.of(IMPORT_BATCH_CONFIRMED, IMPORT_BATCH_CANCELLED),
            IMPORT_BATCH_CONFIRMED, Set.of(IMPORT_BATCH_PROCESSING),
            IMPORT_BATCH_PROCESSING, Set.of(IMPORT_BATCH_COMPLETED, IMPORT_BATCH_FAILED),
            IMPORT_BATCH_COMPLETED, Set.of(),
            IMPORT_BATCH_FAILED, Set.of(),
            IMPORT_BATCH_CANCELLED, Set.of());

    public static boolean canTransitSubsidyRuleStatus(String from, String to) {
        return allowed(SUBSIDY_RULE_TRANSITIONS, from, to);
    }

    public static boolean canTransitEmpSubsidyStatus(String from, String to) {
        return allowed(EMP_SUBSIDY_TRANSITIONS, from, to);
    }

    public static boolean canTransitRecordStatus(String from, String to) {
        return allowed(RECORD_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitReversalStatus(String from, String to) {
        return allowed(REVERSAL_STATUS_TRANSITIONS, from, to);
    }

    public static boolean canTransitImportBatchStatus(String from, String to) {
        return allowed(IMPORT_BATCH_TRANSITIONS, from, to);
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
    public static final int CURRENCY_CODE_MAX_LEN = 8;
    public static final int EMPLOYEE_TYPE_MAX_LEN = 32;
    public static final int EMPLOYEE_NAME_MAX_LEN = 128;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int EXTERNAL_RECORD_NO_MAX_LEN = 128;
    public static final int SOURCE_SYSTEM_MAX_LEN = 64;
    public static final int SOURCE_RECORD_NO_MAX_LEN = 128;
    public static final int ERROR_MESSAGE_MAX_LEN = 2000;
    public static final int IDEMPOTENCY_KEY_MAX_LEN = 128;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int SNAPSHOT_MAX_LEN = 60000;
    public static final int QUANTITY_SCALE = 4;
    public static final int AMOUNT_SCALE = 2;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认原因
    public static final String DEFAULT_CREATE_REASON = "新增员工餐饮业务数据";
    public static final String DEFAULT_UPDATE_REASON = "修改员工餐饮业务数据";
    public static final String DEFAULT_STATUS_REASON = "状态变更";
    public static final String DEFAULT_CONFIRM_REASON = "确认员工餐饮业务数据";
    public static final String DEFAULT_VOID_REASON = "作废就餐记录";
    public static final String DEFAULT_REVERSE_REASON = "冲销员工就餐消费";
    public static final String DEFAULT_PRECHECK_REASON = "预检导入批次";
    public static final String DEFAULT_PROCESS_REASON = "执行导入批次";
    public static final String DEFAULT_CANCEL_REASON = "取消导入批次";
    public static final String DEFAULT_REPLACE_REASON = "整体替换就餐明细";
}
