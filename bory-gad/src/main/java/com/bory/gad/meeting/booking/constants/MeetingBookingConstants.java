package com.bory.gad.meeting.booking.constants;

import java.util.List;

/**
 * GAD-04 会议管理 批次5B 常量：会议预约 / 会议申请 / 会议安排 / 审核历史。
 *
 * <p>状态机与占用口径：
 * <ul>
 *   <li>会议预约：DRAFT →(submit) SUBMITTED →(review) CONFIRMED/REJECTED；REJECTED 可再次提交；
 *       review_result=RETURNED 退回 DRAFT 供修改；DRAFT/SUBMITTED/CONFIRMED →(cancel) CANCELLED；
 *       CONFIRMED →(complete) COMPLETED。</li>
 *   <li>会议申请：DRAFT/RETURNED ⇄ SUBMITTED →(review) APPROVED/REJECTED/RETURNED；
 *       APPROVED →(arrange) ARRANGED（显式动作或安排确认联动）；DRAFT/SUBMITTED/APPROVED →(cancel) CANCELLED。</li>
 *   <li>会议安排：PENDING →(confirm/reject) CONFIRMED/REJECTED；确认回写来源申请 ARRANGED / 来源预约 CONFIRMED。</li>
 *   <li>时间冲突占用：预约明细 PENDING/CONFIRMED 且预约非 CANCELLED/REJECTED；安排明细 ARRANGED/CONFIRMED。</li>
 * </ul>
 */
public final class MeetingBookingConstants {

    private MeetingBookingConstants() {
    }

    // ------------------------------------------------------------ 幂等业务类型
    public static final String BIZ_BOOKING = "GAD_MEETING_BOOKING";
    public static final String BIZ_BOOKING_ROOM = "GAD_MEETING_BOOKING_ROOM";
    public static final String BIZ_APPLICATION = "GAD_MEETING_APPLICATION";
    public static final String BIZ_APPLICATION_ROOM = "GAD_MEETING_APPLICATION_ROOM";
    public static final String BIZ_ARRANGEMENT = "GAD_MEETING_ARRANGEMENT";
    public static final String BIZ_ARRANGEMENT_ROOM = "GAD_MEETING_ARRANGEMENT_ROOM";
    public static final String BIZ_REVIEW_HISTORY = "GAD_MEETING_REVIEW_HISTORY";

    // ------------------------------------------------------------ 发号规则 businessType
    public static final String NUMBER_BOOKING = "GAD_MEETING_BOOKING";
    public static final String NUMBER_APPLICATION = "GAD_MEETING_APPLICATION";
    public static final String NUMBER_ARRANGEMENT = "GAD_MEETING_ARRANGEMENT";

    // ------------------------------------------------------------ 审核历史 business_type
    public static final String REVIEW_BIZ_APPLICATION = "APPLICATION";
    public static final String REVIEW_BIZ_BOOKING = "BOOKING";
    public static final String REVIEW_BIZ_ARRANGEMENT = "ARRANGEMENT";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_REVIEW = "REVIEW";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_ARRANGE = "ARRANGE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_REJECT = "REJECT";

    // ------------------------------------------------------------ 枚举集合
    public static final List<String> BOOKING_TYPES = List.of("FIXED", "TEMPORARY");
    public static final List<String> MEETING_MODES = List.of("ONLINE", "OFFLINE", "HYBRID");
    public static final List<String> RECURRENCE_TYPES = List.of("NONE", "DAILY", "WEEKLY", "MONTHLY");
    public static final List<String> MEETING_TYPES = List.of(
            "DAILY", "MANAGEMENT", "PROJECT", "SPECIAL", "TRAINING", "OTHER");
    public static final List<String> BOOKING_STATUSES = List.of(
            "DRAFT", "SUBMITTED", "CONFIRMED", "REJECTED", "CANCELLED", "COMPLETED");
    public static final List<String> BOOKING_ROOM_STATUSES = List.of(
            "PENDING", "CONFIRMED", "REJECTED", "CANCELLED");
    public static final List<String> APPLICATION_STATUSES = List.of(
            "DRAFT", "SUBMITTED", "APPROVED", "REJECTED", "RETURNED", "ARRANGED", "CANCELLED");
    public static final List<String> ARRANGEMENT_TYPES = List.of("APPLICATION", "BOOKING", "ADJUSTMENT");
    public static final List<String> ARRANGEMENT_STATUSES = List.of("PENDING", "CONFIRMED", "REJECTED");
    public static final List<String> ARRANGEMENT_ROOM_STATUSES = List.of("ARRANGED", "CONFIRMED", "CANCELLED");
    public static final List<String> REVIEW_RESULTS = List.of("APPROVED", "REJECTED", "RETURNED");
    public static final List<String> REVIEW_BUSINESS_TYPES = List.of("APPLICATION", "BOOKING", "ARRANGEMENT");
    /** 会议申请会议室期望布局枚举，与 5A 会议室座位布局类型保持一致。 */
    public static final List<String> LAYOUT_TYPES = List.of(
            "THEATER", "CLASSROOM", "U_SHAPE", "BOARDROOM", "ROUND", "OTHER");

    // ------------------------------------------------------------ 状态常量
    public static final String DEFAULT_MEETING_MODE = "OFFLINE";
    public static final String DEFAULT_RECURRENCE_TYPE = "NONE";

    public static final String BOOKING_STATUS_DRAFT = "DRAFT";
    public static final String BOOKING_STATUS_SUBMITTED = "SUBMITTED";
    public static final String BOOKING_STATUS_CONFIRMED = "CONFIRMED";
    public static final String BOOKING_STATUS_REJECTED = "REJECTED";
    public static final String BOOKING_STATUS_CANCELLED = "CANCELLED";
    public static final String BOOKING_STATUS_COMPLETED = "COMPLETED";

    public static final String BOOKING_ROOM_STATUS_PENDING = "PENDING";
    public static final String BOOKING_ROOM_STATUS_CONFIRMED = "CONFIRMED";
    public static final String BOOKING_ROOM_STATUS_REJECTED = "REJECTED";
    public static final String BOOKING_ROOM_STATUS_CANCELLED = "CANCELLED";

    public static final String APPLICATION_STATUS_DRAFT = "DRAFT";
    public static final String APPLICATION_STATUS_SUBMITTED = "SUBMITTED";
    public static final String APPLICATION_STATUS_APPROVED = "APPROVED";
    public static final String APPLICATION_STATUS_REJECTED = "REJECTED";
    public static final String APPLICATION_STATUS_RETURNED = "RETURNED";
    public static final String APPLICATION_STATUS_ARRANGED = "ARRANGED";
    public static final String APPLICATION_STATUS_CANCELLED = "CANCELLED";

    public static final String REVIEW_RESULT_APPROVED = "APPROVED";
    public static final String REVIEW_RESULT_REJECTED = "REJECTED";
    public static final String REVIEW_RESULT_RETURNED = "RETURNED";

    public static final String ARRANGEMENT_TYPE_APPLICATION = "APPLICATION";
    public static final String ARRANGEMENT_TYPE_BOOKING = "BOOKING";
    public static final String ARRANGEMENT_TYPE_ADJUSTMENT = "ADJUSTMENT";

    public static final String ARRANGEMENT_STATUS_PENDING = "PENDING";
    public static final String ARRANGEMENT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String ARRANGEMENT_STATUS_REJECTED = "REJECTED";

    public static final String ARRANGEMENT_ROOM_STATUS_ARRANGED = "ARRANGED";
    public static final String ARRANGEMENT_ROOM_STATUS_CONFIRMED = "CONFIRMED";
    public static final String ARRANGEMENT_ROOM_STATUS_CANCELLED = "CANCELLED";

    // ------------------------------------------------------------ 状态流转允许集合
    /** 会议预约仅 DRAFT 可编辑。 */
    public static final List<String> BOOKING_EDITABLE_STATUSES = List.of(BOOKING_STATUS_DRAFT);
    /** 会议预约 DRAFT 可提交，REJECTED 可再次提交。 */
    public static final List<String> BOOKING_SUBMITTABLE_STATUSES = List.of(
            BOOKING_STATUS_DRAFT, BOOKING_STATUS_REJECTED);
    public static final List<String> BOOKING_REVIEWABLE_STATUSES = List.of(BOOKING_STATUS_SUBMITTED);
    public static final List<String> BOOKING_CANCELLABLE_STATUSES = List.of(
            BOOKING_STATUS_DRAFT, BOOKING_STATUS_SUBMITTED, BOOKING_STATUS_CONFIRMED);
    public static final List<String> BOOKING_COMPLETABLE_STATUSES = List.of(BOOKING_STATUS_CONFIRMED);

    /** 会议申请 DRAFT/RETURNED 可编辑并再次提交。 */
    public static final List<String> APPLICATION_EDITABLE_STATUSES = List.of(
            APPLICATION_STATUS_DRAFT, APPLICATION_STATUS_RETURNED);
    public static final List<String> APPLICATION_SUBMITTABLE_STATUSES = List.of(
            APPLICATION_STATUS_DRAFT, APPLICATION_STATUS_RETURNED);
    public static final List<String> APPLICATION_REVIEWABLE_STATUSES = List.of(APPLICATION_STATUS_SUBMITTED);
    public static final List<String> APPLICATION_ARRANGEABLE_STATUSES = List.of(APPLICATION_STATUS_APPROVED);
    public static final List<String> APPLICATION_CANCELLABLE_STATUSES = List.of(
            APPLICATION_STATUS_DRAFT, APPLICATION_STATUS_SUBMITTED, APPLICATION_STATUS_APPROVED);

    /** 会议安排仅 PENDING 可编辑/确认/驳回。 */
    public static final List<String> ARRANGEMENT_EDITABLE_STATUSES = List.of(ARRANGEMENT_STATUS_PENDING);
    public static final List<String> ARRANGEMENT_CONFIRMABLE_STATUSES = List.of(ARRANGEMENT_STATUS_PENDING);
    public static final List<String> ARRANGEMENT_REJECTABLE_STATUSES = List.of(ARRANGEMENT_STATUS_PENDING);

    /** 安排来源单据允许状态。 */
    public static final List<String> ARRANGEMENT_SOURCE_APPLICATION_STATUSES = List.of(
            APPLICATION_STATUS_APPROVED, APPLICATION_STATUS_ARRANGED);
    public static final List<String> ARRANGEMENT_SOURCE_BOOKING_STATUSES = List.of(
            BOOKING_STATUS_SUBMITTED, BOOKING_STATUS_CONFIRMED);

    // ------------------------------------------------------------ 时间冲突占用口径
    /** 预约明细占用状态：PENDING/CONFIRMED。 */
    public static final List<String> BOOKING_ROOM_ACTIVE_STATUSES = List.of(
            BOOKING_ROOM_STATUS_PENDING, BOOKING_ROOM_STATUS_CONFIRMED);
    /** 预约主表排除状态：CANCELLED/REJECTED 不占用时段。 */
    public static final List<String> BOOKING_OCCUPY_EXCLUDED_STATUSES = List.of(
            BOOKING_STATUS_CANCELLED, BOOKING_STATUS_REJECTED);
    /** 安排明细占用状态：ARRANGED/CONFIRMED。 */
    public static final List<String> ARRANGEMENT_ROOM_ACTIVE_STATUSES = List.of(
            ARRANGEMENT_ROOM_STATUS_ARRANGED, ARRANGEMENT_ROOM_STATUS_CONFIRMED);

    // ------------------------------------------------------------ 审核默认理由
    public static final String DEFAULT_APPROVE_REASON = "审核通过";
    public static final String DEFAULT_REJECT_REASON = "审核拒绝";
    public static final String DEFAULT_RETURN_REASON = "审核退回";
    public static final String DEFAULT_CONFIRM_REASON = "安排确认";
    public static final String DEFAULT_ARRANGEMENT_REJECT_REASON = "安排驳回";
    public static final String DEFAULT_APPLICATION_ARRANGE_REASON = "会议申请已安排";
    public static final String DEFAULT_BOOKING_SUBMIT_REASON = "提交会议预约";
    public static final String DEFAULT_APPLICATION_SUBMIT_REASON = "提交会议申请";
    public static final String DEFAULT_BOOKING_COMPLETE_REASON = "完成会议预约";
    public static final String DEFAULT_APPLICATION_CANCEL_REASON = "取消会议申请";

    // ------------------------------------------------------------ 长度边界
    public static final int NUMBER_MAX_LEN = 64;
    public static final int SUBJECT_MAX_LEN = 255;
    public static final int MEETING_TYPE_MAX_LEN = 32;
    public static final int PURPOSE_MAX_LEN = 4000;
    public static final int REVIEW_COMMENT_MAX_LEN = 1000;
    public static final int CANCEL_REASON_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int APPLICATION_ROOM_REMARK_MAX_LEN = 500;
    public static final int ONLINE_PLATFORM_MAX_LEN = 128;
    public static final int ONLINE_URL_MAX_LEN = 1000;
    public static final int JSON_MAX_LEN = 4000;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    /** 单次预约/安排的最大天数跨度，防止极端区间导致逐日开放时段校验失控。 */
    public static final int MAX_SPAN_DAYS = 366;
}
