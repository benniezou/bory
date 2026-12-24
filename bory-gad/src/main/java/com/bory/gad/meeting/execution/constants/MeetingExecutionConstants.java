package com.bory.gad.meeting.execution.constants;

import java.util.List;

/**
 * GAD-04 会议管理 批次5D 常量：会议服务申请 / 服务申请明细 / 服务执行记录 / 会议执行日志 / 会议现场异常。
 *
 * <p>会议服务申请状态机：
 * <ul>
 *   <li>DRAFT →(submit) SUBMITTED；</li>
 *   <li>SUBMITTED →(confirm) CONFIRMED / →(reject，必填原因) REJECTED；</li>
 *   <li>CONFIRMED/REJECTED →(assign/process) PROCESSING；</li>
 *   <li>PROCESSING →(assign，改派) PROCESSING；</li>
 *   <li>PROCESSING →(complete，必填执行结果) COMPLETED；</li>
 *   <li>DRAFT/SUBMITTED/CONFIRMED/PROCESSING →(cancel，必填原因) CANCELLED；</li>
 *   <li>仅 DRAFT 可编辑（主档 + 明细整单替换）。</li>
 * </ul>
 *
 * <p>会议服务执行记录：仅 CONFIRMED/PROCESSING 的申请可创建执行记录（申请联动为 PROCESSING 并补齐 assigned_to）；
 * 完成执行记录时联动申请为 COMPLETED 并回填 completed_at/result_description；
 * 验收仅允许 PENDING → ACCEPTED/REJECTED，验收人不得为执行人；验收驳回时申请 COMPLETED → PROCESSING 重开，
 * 允许重新创建执行记录返工；执行记录自身验收状态不可再次验收。
 *
 * <p>会议执行日志（联动 5C gad_meeting）：START/PAUSE/RESUME/END/POSTPONE/CANCEL/EXTEND 必须满足来源状态白名单，
 * 以 data_version CAS 更新正式会议并递增 data_version；EXCEPTION 与通用 record 仅登记日志不改会议状态；
 * 终态 COMPLETED/CANCELLED 禁止除 EXCEPTION/record 以外的任何执行动作。
 *
 * <p>会议现场异常状态机：OPEN →(assign) PROCESSING →(resolve，必填处理结果) RESOLVED →(verify，复核关闭) CLOSED；
 * 仅 OPEN/PROCESSING 可编辑/指派；复核人不得为解决人。
 */
public final class MeetingExecutionConstants {

    private MeetingExecutionConstants() {
    }

    // ------------------------------------------------------------ 业务类型（幂等/审计）
    /** 关联 5C 正式会议主档（gad_meeting）的审计业务类型。 */
    public static final String BIZ_MEETING = "GAD_MEETING";
    public static final String BIZ_SERVICE_REQUEST = "GAD_MEETING_SERVICE_REQUEST";
    public static final String BIZ_SERVICE_EXECUTION = "GAD_MEETING_SERVICE_EXECUTION";
    public static final String BIZ_EXECUTION_LOG = "GAD_MEETING_EXECUTION_LOG";
    public static final String BIZ_EXCEPTION = "GAD_MEETING_EXCEPTION";

    // ------------------------------------------------------------ 编号规则
    public static final String NUMBER_SERVICE = "GAD_MEETING_SERVICE";
    public static final String NUMBER_SERVICE_EXECUTION = "GAD_MEETING_SERVICE_EXECUTION";
    public static final String NUMBER_EXCEPTION = "GAD_MEETING_EXCEPTION";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_ASSIGN = "ASSIGN";
    public static final String ACTION_PROCESS = "PROCESS";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_EXECUTE = "EXECUTE";
    public static final String ACTION_EXECUTE_COMPLETE = "EXECUTE_COMPLETE";
    public static final String ACTION_ACCEPT = "ACCEPT";
    public static final String ACTION_ACCEPT_REJECT = "ACCEPT_REJECT";
    public static final String ACTION_RESOLVE = "RESOLVE";
    public static final String ACTION_VERIFY = "VERIFY";

    // ------------------------------------------------------------ 会议服务申请
    public static final List<String> SERVICE_TYPES = List.of(
            "EQUIPMENT", "REFRESHMENT", "CATERING", "ROOM_SETUP", "ONSITE_SUPPORT", "OTHER");

    public static final String SERVICE_STATUS_DRAFT = "DRAFT";
    public static final String SERVICE_STATUS_SUBMITTED = "SUBMITTED";
    public static final String SERVICE_STATUS_CONFIRMED = "CONFIRMED";
    public static final String SERVICE_STATUS_REJECTED = "REJECTED";
    public static final String SERVICE_STATUS_PROCESSING = "PROCESSING";
    public static final String SERVICE_STATUS_COMPLETED = "COMPLETED";
    public static final String SERVICE_STATUS_CANCELLED = "CANCELLED";

    public static final List<String> SERVICE_REQUEST_STATUSES = List.of(
            SERVICE_STATUS_DRAFT, SERVICE_STATUS_SUBMITTED, SERVICE_STATUS_CONFIRMED,
            SERVICE_STATUS_REJECTED, SERVICE_STATUS_PROCESSING, SERVICE_STATUS_COMPLETED,
            SERVICE_STATUS_CANCELLED);
    public static final List<String> SERVICE_REQUEST_EDITABLE_STATUSES = List.of(SERVICE_STATUS_DRAFT);
    public static final List<String> SERVICE_REQUEST_SUBMITTABLE_FROM = List.of(SERVICE_STATUS_DRAFT);
    public static final List<String> SERVICE_REQUEST_CONFIRMABLE_FROM = List.of(SERVICE_STATUS_SUBMITTED);
    public static final List<String> SERVICE_REQUEST_REJECTABLE_FROM = List.of(SERVICE_STATUS_SUBMITTED);
    public static final List<String> SERVICE_REQUEST_ASSIGNABLE_FROM = List.of(
            SERVICE_STATUS_CONFIRMED, SERVICE_STATUS_REJECTED, SERVICE_STATUS_PROCESSING);
    public static final List<String> SERVICE_REQUEST_PROCESSABLE_FROM = List.of(
            SERVICE_STATUS_CONFIRMED, SERVICE_STATUS_REJECTED);
    public static final List<String> SERVICE_REQUEST_COMPLETABLE_FROM = List.of(SERVICE_STATUS_PROCESSING);
    public static final List<String> SERVICE_REQUEST_CANCELLABLE_STATUSES = List.of(
            SERVICE_STATUS_DRAFT, SERVICE_STATUS_SUBMITTED, SERVICE_STATUS_CONFIRMED,
            SERVICE_STATUS_PROCESSING);

    // ------------------------------------------------------------ 服务申请明细
    public static final List<String> SERVICE_ITEM_TYPES = List.of(
            "RESOURCE", "CONSUMABLE", "FOOD", "SERVICE", "OTHER");

    // ------------------------------------------------------------ 会议服务执行记录
    public static final String ACCEPTANCE_PENDING = "PENDING";
    public static final String ACCEPTANCE_ACCEPTED = "ACCEPTED";
    public static final String ACCEPTANCE_REJECTED = "REJECTED";
    public static final List<String> ACCEPTANCE_STATUSES = List.of(
            ACCEPTANCE_PENDING, ACCEPTANCE_ACCEPTED, ACCEPTANCE_REJECTED);
    public static final List<String> ACCEPTANCE_DECISIONS = List.of(
            ACCEPTANCE_ACCEPTED, ACCEPTANCE_REJECTED);
    public static final List<String> EXECUTION_CREATABLE_REQUEST_STATUSES = List.of(
            SERVICE_STATUS_CONFIRMED, SERVICE_STATUS_PROCESSING);
    public static final List<String> EXECUTION_COMPLETABLE_REQUEST_STATUSES = List.of(
            SERVICE_STATUS_PROCESSING);
    public static final List<String> EXECUTION_ACCEPTABLE_ACCEPTANCE_STATUSES = List.of(
            ACCEPTANCE_PENDING);

    // ------------------------------------------------------------ 会议执行日志
    public static final String LOG_ACTION_START = "START";
    public static final String LOG_ACTION_PAUSE = "PAUSE";
    public static final String LOG_ACTION_RESUME = "RESUME";
    public static final String LOG_ACTION_END = "END";
    public static final String LOG_ACTION_POSTPONE = "POSTPONE";
    public static final String LOG_ACTION_CANCEL = "CANCEL";
    public static final String LOG_ACTION_EXTEND = "EXTEND";
    public static final String LOG_ACTION_EXCEPTION = "EXCEPTION";
    public static final List<String> EXECUTION_ACTION_TYPES = List.of(
            LOG_ACTION_START, LOG_ACTION_PAUSE, LOG_ACTION_RESUME, LOG_ACTION_END,
            LOG_ACTION_POSTPONE, LOG_ACTION_CANCEL, LOG_ACTION_EXTEND, LOG_ACTION_EXCEPTION);

    /** 引用 5C 正式会议状态名（PLANNED/READY/IN_PROGRESS/PAUSED/COMPLETED/POSTPONED/CANCELLED）。 */
    public static final String MEETING_STATUS_READY = "READY";
    public static final String MEETING_STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String MEETING_STATUS_PAUSED = "PAUSED";
    public static final String MEETING_STATUS_COMPLETED = "COMPLETED";
    public static final String MEETING_STATUS_POSTPONED = "POSTPONED";
    public static final String MEETING_STATUS_CANCELLED = "CANCELLED";

    public static final List<String> LOG_START_FROM = List.of("READY", "PLANNED");
    public static final List<String> LOG_PAUSE_FROM = List.of(MEETING_STATUS_IN_PROGRESS);
    public static final List<String> LOG_RESUME_FROM = List.of(MEETING_STATUS_PAUSED);
    public static final List<String> LOG_END_FROM = List.of(
            MEETING_STATUS_IN_PROGRESS, MEETING_STATUS_PAUSED);
    public static final List<String> LOG_POSTPONE_FROM = List.of("PLANNED", "READY");
    public static final List<String> LOG_CANCEL_FROM = List.of(
            "PLANNED", "READY", MEETING_STATUS_POSTPONED, MEETING_STATUS_IN_PROGRESS,
            MEETING_STATUS_PAUSED);
    public static final List<String> LOG_EXTEND_FROM = List.of(
            "PLANNED", "READY", MEETING_STATUS_IN_PROGRESS, MEETING_STATUS_PAUSED);
    /** 终态：禁止除 EXCEPTION/record 之外的所有执行动作。 */
    public static final List<String> TERMINAL_MEETING_STATUSES = List.of(
            MEETING_STATUS_COMPLETED, MEETING_STATUS_CANCELLED);

    // ------------------------------------------------------------ 会议现场异常
    public static final List<String> EXCEPTION_TYPES = List.of(
            "ROOM", "EQUIPMENT", "ATTENDEE", "NETWORK", "SERVICE", "SAFETY", "OTHER");
    public static final List<String> EXCEPTION_SEVERITIES = List.of(
            "LOW", "MEDIUM", "HIGH", "CRITICAL");
    public static final String SEVERITY_MEDIUM = "MEDIUM";

    public static final String EXCEPTION_STATUS_OPEN = "OPEN";
    public static final String EXCEPTION_STATUS_PROCESSING = "PROCESSING";
    public static final String EXCEPTION_STATUS_RESOLVED = "RESOLVED";
    public static final String EXCEPTION_STATUS_CLOSED = "CLOSED";
    public static final List<String> EXCEPTION_STATUSES = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_PROCESSING,
            EXCEPTION_STATUS_RESOLVED, EXCEPTION_STATUS_CLOSED);
    public static final List<String> EXCEPTION_EDITABLE_STATUSES = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_PROCESSING);
    public static final List<String> EXCEPTION_ASSIGNABLE_FROM = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_PROCESSING);
    public static final List<String> EXCEPTION_RESOLVABLE_FROM = List.of(EXCEPTION_STATUS_PROCESSING);
    public static final List<String> EXCEPTION_VERIFIABLE_FROM = List.of(EXCEPTION_STATUS_RESOLVED);

    // ------------------------------------------------------------ 默认原因
    public static final String DEFAULT_CREATE_REASON = "创建会议服务申请";
    public static final String DEFAULT_SUBMIT_REASON = "提交会议服务申请";
    public static final String DEFAULT_CONFIRM_REASON = "确认会议服务申请";
    public static final String DEFAULT_PROCESS_REASON = "开始处理会议服务申请";
    public static final String DEFAULT_ACCEPT_REASON = "会议服务验收通过";
    public static final String DEFAULT_ACCEPT_REJECT_REASON = "会议服务验收驳回，退回处理中";
    public static final String DEFAULT_START_REASON = "会议开始";
    public static final String DEFAULT_PAUSE_REASON = "会议暂停";
    public static final String DEFAULT_RESUME_REASON = "会议恢复";
    public static final String DEFAULT_END_REASON = "会议结束";
    public static final String DEFAULT_VERIFY_REASON = "复核关闭会议现场异常";

    // ------------------------------------------------------------ 长度与边界
    public static final int NUMBER_MAX_LEN = 64;
    public static final int SERVICE_TYPE_MAX_LEN = 32;
    public static final int DESCRIPTION_MAX_LEN = 2000;
    public static final int RESULT_MAX_LEN = 2000;
    public static final int RESOLUTION_MAX_LEN = 2000;
    public static final int ITEM_NAME_MAX_LEN = 200;
    public static final int SPECIFICATION_MAX_LEN = 500;
    public static final int UNIT_CODE_MAX_LEN = 32;
    public static final int LINE_REMARK_MAX_LEN = 500;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int EXCEPTION_NO_MAX_LEN = 64;
    public static final int REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
}
