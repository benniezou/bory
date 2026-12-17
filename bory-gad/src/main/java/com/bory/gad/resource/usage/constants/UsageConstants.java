package com.bory.gad.resource.usage.constants;

import com.bory.gad.resource.archive.constants.ResourceArchiveConstants;

import java.util.List;

/**
 * GAD-03.5 办公资源使用（预约/借用/维护/检查/异常）常量。
 */
public final class UsageConstants {

    private UsageConstants() {
    }

    // ---------------- 业务类型 / 幂等命名空间 ----------------

    public static final String BIZ_BOOKING = "GAD_RESOURCE_BOOKING";
    public static final String BIZ_LOAN = "GAD_RESOURCE_LOAN";
    public static final String BIZ_MAINTENANCE = "GAD_RESOURCE_MAINTENANCE";
    public static final String BIZ_INSPECTION = "GAD_RESOURCE_INSPECTION";
    public static final String BIZ_EXCEPTION = "GAD_RESOURCE_EXCEPTION";

    // ---------------- 统一编码规则 ----------------

    public static final String NUMBER_BOOKING = "GAD_RESOURCE_BOOKING";
    public static final String NUMBER_LOAN = "GAD_RESOURCE_LOAN";
    public static final String NUMBER_MAINTENANCE = "GAD_RESOURCE_MAINTENANCE";
    public static final String NUMBER_INSPECTION = "GAD_RESOURCE_INSPECTION";
    public static final String NUMBER_EXCEPTION = "GAD_RESOURCE_EXCEPTION";

    // ---------------- 动作码 ----------------

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_REPLACE_LINES = "REPLACE_LINES";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_CHECKIN = "CHECKIN";
    public static final String ACTION_CHECKOUT = "CHECKOUT";
    public static final String ACTION_NOSHOW = "NO_SHOW";
    public static final String ACTION_RETURN = "RETURN";
    public static final String ACTION_OVERDUE = "OVERDUE";
    public static final String ACTION_PLAN = "PLAN";
    public static final String ACTION_START = "START";
    public static final String ACTION_FINISH = "FINISH";
    public static final String ACTION_ACCEPT = "ACCEPT";
    public static final String ACTION_ASSIGN = "ASSIGN";
    public static final String ACTION_PROCESS = "PROCESS";
    public static final String ACTION_RESOLVE = "RESOLVE";
    public static final String ACTION_VERIFY = "VERIFY";

    // ---------------- 资源档案状态（复用 4B 常量） ----------------

    public static final String RESOURCE_STATUS_DRAFT = ResourceArchiveConstants.STATUS_DRAFT;
    public static final String RESOURCE_STATUS_AVAILABLE = ResourceArchiveConstants.STATUS_AVAILABLE;
    public static final String RESOURCE_STATUS_BORROWED = ResourceArchiveConstants.STATUS_BORROWED;
    public static final String RESOURCE_STATUS_MAINTENANCE = ResourceArchiveConstants.STATUS_MAINTENANCE;
    public static final String RESOURCE_STATUS_SCRAPPED = ResourceArchiveConstants.STATUS_SCRAPPED;
    public static final String RESOURCE_STATUS_CLOSED = ResourceArchiveConstants.STATUS_CLOSED;
    public static final String RESOURCE_STATUS_IN_USE = ResourceArchiveConstants.STATUS_IN_USE;

    /** 资源档案状态：草稿/已报废/已关闭，均不允许被预约、借用、维护、检查 */
    public static final List<String> RESOURCE_BLOCKED_STATUSES = List.of(
            RESOURCE_STATUS_DRAFT, RESOURCE_STATUS_SCRAPPED, RESOURCE_STATUS_CLOSED);

    /** 借出确认时禁止借出的资源状态（含已借出） */
    public static final List<String> RESOURCE_LOAN_BLOCKED_STATUSES = List.of(
            RESOURCE_STATUS_DRAFT, RESOURCE_STATUS_SCRAPPED, RESOURCE_STATUS_CLOSED, RESOURCE_STATUS_BORROWED);

    /** 共享模式：仅共享资源允许预约 */
    public static final String MODE_SHARED = ResourceArchiveConstants.MODE_SHARED;

    // ---------------- 预约（gad_resource_booking） ----------------

    public static final String BOOKING_STATUS_DRAFT = "DRAFT";
    public static final String BOOKING_STATUS_SUBMITTED = "SUBMITTED";
    public static final String BOOKING_STATUS_CONFIRMED = "CONFIRMED";
    public static final String BOOKING_STATUS_REJECTED = "REJECTED";
    public static final String BOOKING_STATUS_CANCELLED = "CANCELLED";
    public static final String BOOKING_STATUS_IN_USE = "IN_USE";
    public static final String BOOKING_STATUS_COMPLETED = "COMPLETED";
    public static final String BOOKING_STATUS_NO_SHOW = "NO_SHOW";

    public static final List<String> BOOKING_CANCELLABLE_STATUSES = List.of(
            BOOKING_STATUS_DRAFT, BOOKING_STATUS_SUBMITTED, BOOKING_STATUS_CONFIRMED);

    /** 参与时段冲突判定的预约状态 */
    public static final List<String> BOOKING_CONFLICT_STATUSES = List.of(
            BOOKING_STATUS_CONFIRMED, BOOKING_STATUS_IN_USE);

    // ---------------- 借用（gad_resource_loan / gad_resource_loan_line） ----------------

    public static final String LOAN_STATUS_DRAFT = "DRAFT";
    public static final String LOAN_STATUS_SUBMITTED = "SUBMITTED";
    public static final String LOAN_STATUS_CONFIRMED = "CONFIRMED";
    public static final String LOAN_STATUS_REJECTED = "REJECTED";
    public static final String LOAN_STATUS_BORROWED = "BORROWED";
    public static final String LOAN_STATUS_PARTIAL_RETURN = "PARTIAL_RETURN";
    public static final String LOAN_STATUS_RETURNED = "RETURNED";
    public static final String LOAN_STATUS_OVERDUE = "OVERDUE";
    public static final String LOAN_STATUS_CANCELLED = "CANCELLED";

    public static final List<String> LOAN_CANCELLABLE_STATUSES = List.of(
            LOAN_STATUS_DRAFT, LOAN_STATUS_SUBMITTED);

    public static final List<String> LOAN_RETURNABLE_STATUSES = List.of(
            LOAN_STATUS_BORROWED, LOAN_STATUS_PARTIAL_RETURN, LOAN_STATUS_OVERDUE);

    public static final List<String> LOAN_OVERDUEABLE_STATUSES = List.of(
            LOAN_STATUS_BORROWED, LOAN_STATUS_PARTIAL_RETURN);

    public static final String LOAN_LINE_STATUS_PENDING = "PENDING";
    public static final String LOAN_LINE_STATUS_BORROWED = "BORROWED";
    public static final String LOAN_LINE_STATUS_PARTIAL_RETURN = "PARTIAL_RETURN";
    public static final String LOAN_LINE_STATUS_RETURNED = "RETURNED";
    public static final String LOAN_LINE_STATUS_OVERDUE = "OVERDUE";

    public static final List<String> LOAN_LINE_ACTIVE_STATUSES = List.of(
            LOAN_LINE_STATUS_BORROWED, LOAN_LINE_STATUS_PARTIAL_RETURN);

    // ---------------- 维护（gad_resource_maintenance / gad_resource_maintenance_line） ----------------

    public static final String MAINTENANCE_STATUS_DRAFT = "DRAFT";
    public static final String MAINTENANCE_STATUS_PLANNED = "PLANNED";
    public static final String MAINTENANCE_STATUS_PROCESSING = "PROCESSING";
    public static final String MAINTENANCE_STATUS_WAIT_ACCEPTANCE = "WAIT_ACCEPTANCE";
    public static final String MAINTENANCE_STATUS_COMPLETED = "COMPLETED";
    public static final String MAINTENANCE_STATUS_CANCELLED = "CANCELLED";

    public static final List<String> MAINTENANCE_LINES_EDITABLE_STATUSES = List.of(
            MAINTENANCE_STATUS_DRAFT, MAINTENANCE_STATUS_PLANNED);

    public static final List<String> MAINTENANCE_CANCELLABLE_STATUSES = List.of(
            MAINTENANCE_STATUS_DRAFT, MAINTENANCE_STATUS_PLANNED, MAINTENANCE_STATUS_PROCESSING);

    public static final List<String> MAINTENANCE_TYPES = List.of(
            "PREVENTIVE", "REPAIR", "INSPECTION", "CALIBRATION", "OTHER");

    public static final List<String> MAINTENANCE_SOURCE_TYPES = List.of(
            "SCHEDULED", "TEMPORARY", "FAULT");

    public static final List<String> MAINTENANCE_LINE_RESULT_STATUSES = List.of(
            "PASS", "FAIL", "NA");

    // ---------------- 检查（gad_resource_inspection） ----------------

    public static final List<String> INSPECTION_TYPES = List.of(
            "PERIODIC", "TEMPORARY", "SAFETY", "OTHER");

    public static final List<String> INSPECTION_RESULT_STATUSES = List.of(
            "PASS", "FAIL", "CONDITIONAL");

    /** 需要填写检查发现的结果状态 */
    public static final List<String> INSPECTION_FINDING_REQUIRED_RESULTS = List.of(
            "FAIL", "CONDITIONAL");

    public static final String INSPECTION_STATUS_PLANNED = "PLANNED";
    public static final String INSPECTION_STATUS_PROCESSING = "PROCESSING";
    public static final String INSPECTION_STATUS_COMPLETED = "COMPLETED";
    public static final String INSPECTION_STATUS_CANCELLED = "CANCELLED";

    // ---------------- 异常（gad_resource_exception） ----------------

    public static final List<String> EXCEPTION_TYPES = List.of(
            "DAMAGE", "LOSS", "FAULT", "LOCATION", "OWNERSHIP", "OVERDUE", "OTHER");

    public static final List<String> EXCEPTION_SEVERITIES = List.of(
            "LOW", "MEDIUM", "HIGH", "CRITICAL");

    public static final String EXCEPTION_SEVERITY_DEFAULT = "MEDIUM";

    public static final String EXCEPTION_STATUS_OPEN = "OPEN";
    public static final String EXCEPTION_STATUS_ASSIGNED = "ASSIGNED";
    public static final String EXCEPTION_STATUS_PROCESSING = "PROCESSING";
    public static final String EXCEPTION_STATUS_RESOLVED = "RESOLVED";
    public static final String EXCEPTION_STATUS_CLOSED = "CLOSED";

    public static final List<String> EXCEPTION_EDITABLE_STATUSES = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_ASSIGNED);

    // ---------------- 字段长度上限 ----------------

    public static final int PURPOSE_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 500;
    public static final int REMARK_MAX_LEN = 500;
    public static final int CONDITION_MAX_LEN = 1000;
    public static final int DESCRIPTION_MAX_LEN = 2000;
    public static final int RESULT_DESC_MAX_LEN = 2000;
    public static final int FINDING_MAX_LEN = 2000;
    public static final int CORRECTIVE_MAX_LEN = 2000;
    public static final int RESOLUTION_MAX_LEN = 2000;
    public static final int ITEM_CODE_MAX_LEN = 64;
    public static final int ITEM_NAME_MAX_LEN = 128;
    public static final int STANDARD_DESC_MAX_LEN = 1000;
    public static final int ITEM_RESULT_DESC_MAX_LEN = 1000;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int AUDIT_REASON_MAX_LEN = 500;
}
