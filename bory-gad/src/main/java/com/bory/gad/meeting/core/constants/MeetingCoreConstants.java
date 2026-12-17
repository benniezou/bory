package com.bory.gad.meeting.core.constants;

import java.util.List;

/**
 * GAD-04 会议管理 批次5C 常量：正式会议主档 / 会议会议室关联 / 参会人员 / 会议通知 / 参会人员变更历史。
 *
 * <p>正式会议状态机（执行态由 5D 负责，本批只维护计划态）：
 * <ul>
 *   <li>PLANNED →(ready) READY；</li>
 *   <li>PLANNED/READY →(postpone) POSTPONED（必填延期原因）；</li>
 *   <li>POSTPONED →(reschedule) PLANNED（改期填写新计划时间，必填开始/结束时间）；</li>
 *   <li>PLANNED/READY/POSTPONED →(cancel) CANCELLED（必填取消原因）；</li>
 *   <li>仅 PLANNED/READY/POSTPONED 可编辑主档，IN_PROGRESS/PAUSED/COMPLETED/CANCELLED 均不可编辑；</li>
 *   <li>每次更新/状态流转递增 data_version，并以 data_version + 状态做 CAS 乐观锁。</li>
 * </ul>
 *
 * <p>参会人员状态流转白名单：
 * <ul>
 *   <li>invitation_status：PENDING/INVITED/ACCEPTED/DECLINED →(invite) INVITED；
 *       INVITED →(respond ACCEPT/DECLINE) ACCEPTED/DECLINED；PENDING/INVITED →(respond CANCEL) CANCELLED；
 *       ACCEPTED/DECLINED 可再次邀请回到 INVITED，CANCELLED 不允许再次邀请。</li>
 *   <li>attendance_status：NOT_CHECKED →(CHECK_IN/LATE) PRESENT/LATE；PRESENT/LATE →(CHECK_OUT) 保持原状态并写签退时间；
 *       NOT_CHECKED →(LEAVE/ABSENT) LEAVE/ABSENT。</li>
 * </ul>
 *
 * <p>会议通知发送状态：PENDING →(send) SENT / →(fail) FAILED / →(cancel) CANCELLED，SENT/FAILED/CANCELLED 为终态。
 */
public final class MeetingCoreConstants {

    private MeetingCoreConstants() {
    }

    // ------------------------------------------------------------ 幂等/审计业务类型
    public static final String BIZ_MEETING = "GAD_MEETING";
    public static final String NUMBER_MEETING = "GAD_MEETING";
    public static final String BIZ_ROOM_REL = "GAD_MEETING_ROOM_REL";
    public static final String BIZ_ATTENDEE = "GAD_MEETING_ATTENDEE";
    public static final String BIZ_NOTIFICATION = "GAD_MEETING_NOTIFICATION";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_READY = "READY";
    public static final String ACTION_POSTPONE = "POSTPONE";
    public static final String ACTION_RESCHEDULE = "RESCHEDULE";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_REMOVE = "REMOVE";
    public static final String ACTION_INVITE = "INVITE";
    public static final String ACTION_RESPOND = "RESPOND";
    public static final String ACTION_ATTENDANCE = "ATTENDANCE";
    public static final String ACTION_ROLE_CHANGE = "ROLE_CHANGE";
    public static final String ACTION_SEND = "SEND";
    public static final String ACTION_FAIL = "FAIL";

    // ------------------------------------------------------------ 正式会议枚举
    public static final List<String> MEETING_TYPES = List.of(
            "DAILY", "MANAGEMENT", "PROJECT", "SPECIAL", "TRAINING", "OTHER");
    public static final List<String> MEETING_MODES = List.of("ONLINE", "OFFLINE", "HYBRID");
    public static final List<String> MEETING_STATUSES = List.of(
            "PLANNED", "READY", "IN_PROGRESS", "PAUSED", "COMPLETED", "POSTPONED", "CANCELLED");

    public static final String MEETING_STATUS_PLANNED = "PLANNED";
    public static final String MEETING_STATUS_READY = "READY";
    public static final String MEETING_STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String MEETING_STATUS_PAUSED = "PAUSED";
    public static final String MEETING_STATUS_COMPLETED = "COMPLETED";
    public static final String MEETING_STATUS_POSTPONED = "POSTPONED";
    public static final String MEETING_STATUS_CANCELLED = "CANCELLED";

    /** 仅计划态（PLANNED/READY/POSTPONED）允许编辑主档。 */
    public static final List<String> MEETING_EDITABLE_STATUSES = List.of(
            MEETING_STATUS_PLANNED, MEETING_STATUS_READY, MEETING_STATUS_POSTPONED);
    public static final List<String> MEETING_READY_FROM_STATUSES = List.of(MEETING_STATUS_PLANNED);
    public static final List<String> MEETING_POSTPONABLE_STATUSES = List.of(
            MEETING_STATUS_PLANNED, MEETING_STATUS_READY);
    public static final List<String> MEETING_RESCHEDULABLE_STATUSES = List.of(MEETING_STATUS_POSTPONED);
    public static final List<String> MEETING_CANCELLABLE_STATUSES = List.of(
            MEETING_STATUS_PLANNED, MEETING_STATUS_READY, MEETING_STATUS_POSTPONED);
    /** 会议处于这些状态时不允许维护会议室关联（新增/编辑/移除）。 */
    public static final List<String> ROOM_REL_LOCKED_MEETING_STATUSES = List.of(
            MEETING_STATUS_CANCELLED, MEETING_STATUS_COMPLETED);
    /** 会议处于这些状态时不允许新增参会人员。 */
    public static final List<String> ATTENDEE_ADD_BLOCKED_MEETING_STATUSES = List.of(
            MEETING_STATUS_CANCELLED, MEETING_STATUS_COMPLETED);

    // ------------------------------------------------------------ 会议会议室关联枚举
    public static final List<String> ROOM_USAGE_TYPES = List.of("MAIN", "BRANCH", "WAITING", "OTHER");
    public static final String ROOM_USAGE_TYPE_MAIN = "MAIN";

    // ------------------------------------------------------------ 参会人员枚举
    public static final List<String> ATTENDEE_TYPES = List.of("INTERNAL", "EXTERNAL");
    public static final String ATTENDEE_TYPE_INTERNAL = "INTERNAL";
    public static final String ATTENDEE_TYPE_EXTERNAL = "EXTERNAL";

    public static final List<String> ATTENDEE_ROLES = List.of(
            "HOST", "CHAIRMAN", "ATTENDEE", "OBSERVER", "RECORDER");
    public static final String ATTENDEE_ROLE_DEFAULT = "ATTENDEE";

    public static final List<String> INVITATION_STATUSES = List.of(
            "PENDING", "INVITED", "ACCEPTED", "DECLINED", "CANCELLED");
    public static final String INVITATION_STATUS_PENDING = "PENDING";
    public static final String INVITATION_STATUS_INVITED = "INVITED";
    public static final String INVITATION_STATUS_ACCEPTED = "ACCEPTED";
    public static final String INVITATION_STATUS_DECLINED = "DECLINED";
    public static final String INVITATION_STATUS_CANCELLED = "CANCELLED";

    public static final List<String> ATTENDANCE_STATUSES = List.of(
            "NOT_CHECKED", "PRESENT", "LATE", "ABSENT", "LEAVE");
    public static final String ATTENDANCE_STATUS_NOT_CHECKED = "NOT_CHECKED";
    public static final String ATTENDANCE_STATUS_PRESENT = "PRESENT";
    public static final String ATTENDANCE_STATUS_LATE = "LATE";
    public static final String ATTENDANCE_STATUS_ABSENT = "ABSENT";
    public static final String ATTENDANCE_STATUS_LEAVE = "LEAVE";

    /** 邀请白名单：PENDING/INVITED/ACCEPTED/DECLINED 可邀请或再次邀请，CANCELLED 不允许。 */
    public static final List<String> INVITATION_INVITABLE_FROM = List.of(
            INVITATION_STATUS_PENDING, INVITATION_STATUS_INVITED,
            INVITATION_STATUS_ACCEPTED, INVITATION_STATUS_DECLINED);
    /** 接受/拒绝白名单：仅 INVITED 可响应。 */
    public static final List<String> INVITATION_RESPONDABLE_FROM = List.of(INVITATION_STATUS_INVITED);
    /** 取消邀请白名单：仅 PENDING/INVITED 可取消。 */
    public static final List<String> INVITATION_CANCELLABLE_FROM = List.of(
            INVITATION_STATUS_PENDING, INVITATION_STATUS_INVITED);

    /** 签到白名单：仅 NOT_CHECKED 可签到/标记迟到/请假/缺席。 */
    public static final List<String> ATTENDANCE_CHECKIN_FROM = List.of(ATTENDANCE_STATUS_NOT_CHECKED);
    /** 签退白名单：仅已签到（PRESENT/LATE）可签退。 */
    public static final List<String> ATTENDANCE_CHECKOUT_FROM = List.of(
            ATTENDANCE_STATUS_PRESENT, ATTENDANCE_STATUS_LATE);
    /** 请假/缺席标记白名单：仅 NOT_CHECKED 可标记。 */
    public static final List<String> ATTENDANCE_EXCUSE_FROM = List.of(ATTENDANCE_STATUS_NOT_CHECKED);

    public static final String RESPONSE_ACCEPT = "ACCEPT";
    public static final String RESPONSE_DECLINE = "DECLINE";
    public static final String RESPONSE_CANCEL = "CANCEL";

    public static final String ATTENDANCE_ACTION_CHECK_IN = "CHECK_IN";
    public static final String ATTENDANCE_ACTION_LATE = "LATE";
    public static final String ATTENDANCE_ACTION_CHECK_OUT = "CHECK_OUT";
    public static final String ATTENDANCE_ACTION_LEAVE = "LEAVE";
    public static final String ATTENDANCE_ACTION_ABSENT = "ABSENT";
    public static final List<String> ATTENDANCE_ACTIONS = List.of(
            ATTENDANCE_ACTION_CHECK_IN, ATTENDANCE_ACTION_LATE, ATTENDANCE_ACTION_CHECK_OUT,
            ATTENDANCE_ACTION_LEAVE, ATTENDANCE_ACTION_ABSENT);

    public static final List<String> HISTORY_CHANGE_TYPES = List.of(
            "ADD", "REMOVE", "ROLE_CHANGE", "STATUS_CHANGE");
    public static final String CHANGE_TYPE_ADD = "ADD";
    public static final String CHANGE_TYPE_REMOVE = "REMOVE";
    public static final String CHANGE_TYPE_ROLE_CHANGE = "ROLE_CHANGE";
    public static final String CHANGE_TYPE_STATUS_CHANGE = "STATUS_CHANGE";

    // ------------------------------------------------------------ 会议通知枚举
    public static final List<String> NOTIFICATION_RECIPIENT_TYPES = List.of("EMPLOYEE", "VISITOR", "OTHER");
    public static final List<String> NOTIFICATION_TYPES = List.of(
            "INVITATION", "CHANGE", "CANCEL", "REMINDER");
    public static final List<String> NOTIFICATION_CHANNELS = List.of("SYSTEM", "EMAIL", "SMS", "OTHER");
    public static final List<String> NOTIFICATION_SEND_STATUSES = List.of(
            "PENDING", "SENT", "FAILED", "CANCELLED");
    public static final String SEND_STATUS_PENDING = "PENDING";
    public static final String SEND_STATUS_SENT = "SENT";
    public static final String SEND_STATUS_FAILED = "FAILED";
    public static final String SEND_STATUS_CANCELLED = "CANCELLED";

    // ------------------------------------------------------------ 默认原因
    public static final String DEFAULT_READY_REASON = "会议就绪";
    public static final String DEFAULT_RESCHEDULE_REASON = "会议改期";
    public static final String DEFAULT_INVITE_REASON = "发送参会邀请";
    public static final String DEFAULT_ACCEPT_REASON = "接受邀请";
    public static final String DEFAULT_DECLINE_REASON = "拒绝邀请";
    public static final String DEFAULT_CANCEL_INVITE_REASON = "取消邀请";
    public static final String DEFAULT_NOTIFICATION_SEND_REASON = "标记会议通知已发送";
    public static final String DEFAULT_NOTIFICATION_CANCEL_REASON = "取消会议通知";
    public static final String DEFAULT_ATTENDEE_REMOVE_REASON = "移除参会人员";
    public static final String DEFAULT_MEETING_CREATE_REASON = "创建正式会议";

    // ------------------------------------------------------------ 审计虚拟状态（无状态表的状态日志占位）
    public static final String AUDIT_VIRTUAL_ACTIVE = "ACTIVE";
    public static final String AUDIT_VIRTUAL_REMOVED = "REMOVED";

    // ------------------------------------------------------------ 长度与边界
    public static final int NUMBER_MAX_LEN = 64;
    public static final int SUBJECT_MAX_LEN = 255;
    public static final int ONLINE_PLATFORM_MAX_LEN = 128;
    public static final int ONLINE_URL_MAX_LEN = 1000;
    public static final int MEETING_PASSWORD_MAX_LEN = 255;
    public static final int AGENDA_MAX_LEN = 20000;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int ATTENDEE_REMARK_MAX_LEN = 500;
    public static final int REASON_MAX_LEN = 1000;
    public static final int CHANGE_REASON_MAX_LEN = 1000;
    public static final int NAME_MAX_LEN = 128;
    public static final int MOBILE_MAX_LEN = 32;
    public static final int EMAIL_MAX_LEN = 128;
    public static final int CONTENT_MAX_LEN = 20000;
    public static final int FAILURE_REASON_MAX_LEN = 1000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
}
