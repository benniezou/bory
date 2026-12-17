package com.bory.gad.meeting.minutes.constants;

import java.util.List;

/**
 * GAD-04 会议管理 批次5E 常量：会议纪要 / 纪要版本历史 / 会议决议 / 决议跟踪 / 会议费用 / 费用明细 / 费用归集交接记录。
 *
 * <p>会议纪要状态机：
 * <ul>
 *   <li>DRAFT →(confirm，确认人不得为记录人) CONFIRMED →(publish) PUBLISHED →(archive) ARCHIVED；</li>
 *   <li>版本历史只追加：新建写入 v1 全量快照；每次编辑（含 CONFIRMED/PUBLISHED 修订）版本号 +1 并追加新版本行，
 *       不覆盖旧版本内容（05.7 #6）；已发布后的修订回到 DRAFT 重新确认/发布，原版本行保持只读；</li>
 *   <li>ARCHIVED 为终态，禁止编辑与状态流转。</li>
 * </ul>
 *
 * <p>会议决议状态机（任务跟踪，不等同审批流，05.7 #7）：
 * <ul>
 *   <li>OPEN/IN_PROGRESS/OVERDUE →(track，进度 0&lt;p&lt;100) IN_PROGRESS，进度 0 保持当前状态；</li>
 *   <li>OPEN/IN_PROGRESS/OVERDUE →(complete，必填完成说明，写 completion_note/progress=100/completed_at/
 *       confirmed_by/confirmed_at；完成确认人不得为建立人或责任人) COMPLETED；</li>
 *   <li>OPEN/IN_PROGRESS →(overdue，校验 due_date 已过) OVERDUE；</li>
 *   <li>OPEN/IN_PROGRESS/OVERDUE →(cancel) CANCELLED；</li>
 *   <li>每次进度更新（track/complete）同事务追加 gad_meeting_resolution_tracking。</li>
 * </ul>
 *
 * <p>会议费用登记状态机：
 * <ul>
 *   <li>DRAFT →(submit) SUBMITTED →(confirm，确认人不得为登记人) CONFIRMED / →(reject，必填原因) REJECTED；</li>
 *   <li>DRAFT/REJECTED →(submit) SUBMITTED（驳回后可修改后重新提交）；</li>
 *   <li>DRAFT/SUBMITTED/REJECTED →(cancel，必填原因) CANCELLED；</li>
 *   <li>仅 DRAFT/REJECTED 可编辑主档与整单替换明细；gad10_collect_status 为 SYNCED/REVERSED 时禁止一切编辑/流转。</li>
 * </ul>
 *
 * <p>费用归集交接（05.7 #8，GAD-10 尚未落地，仅实现幂等交接协议）：
 * <ul>
 *   <li>sync_key 固定为 {@code GAD-MEETING-EXPENSE-{expenseId}}，同公司唯一；</li>
 *   <li>trigger：仅 CONFIRMED 且 gad10_collect_status 非 SYNCED/REVERSED 可发起；无记录则新建 PENDING（attempt=1），
 *       已有 PENDING/FAILED 复用原记录重试（attempt+1），已有 SUCCESS/REVERSED 拒绝重复；</li>
 *   <li>mark-success：SUCCESS 且目标一致时幂等返回；写 target_record_id/result_message，联动费用 SYNCED；</li>
 *   <li>mark-failed：SUCCESS 不可标记失败；写 FAILED 与结果说明，联动费用 FAILED，后续可重试；</li>
 *   <li>reverse：仅 SUCCESS/SYNCED → REVERSED，保留 gad10_expense_id/gad10_synced_at 作为冲销追踪，已 REVERSED 禁止再次归集；</li>
 *   <li>check：核对费用 gad10_collect_status / gad10_expense_id 与交接记录 sync_status / target_record_id 一致性。</li>
 * </ul>
 */
public final class MeetingMinutesConstants {

    private MeetingMinutesConstants() {
    }

    // ------------------------------------------------------------ 业务类型（幂等/审计）
    public static final String BIZ_MINUTES = "GAD_MEETING_MINUTES";
    public static final String BIZ_RESOLUTION = "GAD_MEETING_RESOLUTION";
    public static final String BIZ_EXPENSE = "GAD_MEETING_EXPENSE";
    public static final String BIZ_SYNC = "GAD_MEETING_EXPENSE_SYNC";

    // ------------------------------------------------------------ 编号规则
    public static final String NUMBER_MINUTES = "GAD_MEETING_MINUTES";
    public static final String NUMBER_RESOLUTION = "GAD_MEETING_RESOLUTION";
    public static final String NUMBER_EXPENSE = "GAD_MEETING_EXPENSE";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_PUBLISH = "PUBLISH";
    public static final String ACTION_ARCHIVE = "ARCHIVE";
    public static final String ACTION_TRACK = "TRACK";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_OVERDUE = "OVERDUE";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_LINE = "LINE";
    public static final String ACTION_COLLECT_TRIGGER = "COLLECT_TRIGGER";
    public static final String ACTION_COLLECT_RETRY = "COLLECT_RETRY";
    public static final String ACTION_COLLECT_SUCCESS = "COLLECT_SUCCESS";
    public static final String ACTION_COLLECT_FAIL = "COLLECT_FAIL";
    public static final String ACTION_COLLECT_REVERSE = "COLLECT_REVERSE";

    // ------------------------------------------------------------ 会议纪要
    public static final String MINUTES_STATUS_DRAFT = "DRAFT";
    public static final String MINUTES_STATUS_CONFIRMED = "CONFIRMED";
    public static final String MINUTES_STATUS_PUBLISHED = "PUBLISHED";
    public static final String MINUTES_STATUS_ARCHIVED = "ARCHIVED";
    public static final List<String> MINUTES_STATUSES = List.of(
            MINUTES_STATUS_DRAFT, MINUTES_STATUS_CONFIRMED,
            MINUTES_STATUS_PUBLISHED, MINUTES_STATUS_ARCHIVED);
    /** 可编辑状态：草稿、已确认、已发布（修订）；ARCHIVED 禁止编辑。 */
    public static final List<String> MINUTES_EDITABLE_STATUSES = List.of(
            MINUTES_STATUS_DRAFT, MINUTES_STATUS_CONFIRMED, MINUTES_STATUS_PUBLISHED);
    public static final List<String> MINUTES_CONFIRMABLE_FROM = List.of(MINUTES_STATUS_DRAFT);
    public static final List<String> MINUTES_PUBLISHABLE_FROM = List.of(MINUTES_STATUS_CONFIRMED);
    public static final List<String> MINUTES_ARCHIVABLE_FROM = List.of(MINUTES_STATUS_PUBLISHED);

    // ------------------------------------------------------------ 会议决议
    public static final List<String> RESOLUTION_PRIORITIES = List.of("LOW", "NORMAL", "HIGH", "URGENT");
    public static final String PRIORITY_NORMAL = "NORMAL";

    public static final String RESOLUTION_STATUS_OPEN = "OPEN";
    public static final String RESOLUTION_STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String RESOLUTION_STATUS_COMPLETED = "COMPLETED";
    public static final String RESOLUTION_STATUS_OVERDUE = "OVERDUE";
    public static final String RESOLUTION_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> RESOLUTION_STATUSES = List.of(
            RESOLUTION_STATUS_OPEN, RESOLUTION_STATUS_IN_PROGRESS,
            RESOLUTION_STATUS_COMPLETED, RESOLUTION_STATUS_OVERDUE,
            RESOLUTION_STATUS_CANCELLED);
    public static final List<String> RESOLUTION_EDITABLE_STATUSES = List.of(
            RESOLUTION_STATUS_OPEN, RESOLUTION_STATUS_IN_PROGRESS, RESOLUTION_STATUS_OVERDUE);
    public static final List<String> RESOLUTION_TRACKABLE_FROM = List.of(
            RESOLUTION_STATUS_OPEN, RESOLUTION_STATUS_IN_PROGRESS, RESOLUTION_STATUS_OVERDUE);
    public static final List<String> RESOLUTION_COMPLETABLE_FROM = List.of(
            RESOLUTION_STATUS_OPEN, RESOLUTION_STATUS_IN_PROGRESS, RESOLUTION_STATUS_OVERDUE);
    public static final List<String> RESOLUTION_OVERDUE_MARKABLE_FROM = List.of(
            RESOLUTION_STATUS_OPEN, RESOLUTION_STATUS_IN_PROGRESS);
    public static final List<String> RESOLUTION_CANCELLABLE_FROM = List.of(
            RESOLUTION_STATUS_OPEN, RESOLUTION_STATUS_IN_PROGRESS, RESOLUTION_STATUS_OVERDUE);

    // ------------------------------------------------------------ 会议费用登记
    public static final List<String> EXPENSE_TYPES = List.of(
            "VENUE", "CATERING", "TRANSPORT", "EQUIPMENT", "SUPPLIES", "SERVICE", "OTHER");

    public static final String EXPENSE_STATUS_DRAFT = "DRAFT";
    public static final String EXPENSE_STATUS_SUBMITTED = "SUBMITTED";
    public static final String EXPENSE_STATUS_CONFIRMED = "CONFIRMED";
    public static final String EXPENSE_STATUS_REJECTED = "REJECTED";
    public static final String EXPENSE_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> EXPENSE_STATUSES = List.of(
            EXPENSE_STATUS_DRAFT, EXPENSE_STATUS_SUBMITTED, EXPENSE_STATUS_CONFIRMED,
            EXPENSE_STATUS_REJECTED, EXPENSE_STATUS_CANCELLED);
    public static final List<String> EXPENSE_EDITABLE_STATUSES = List.of(
            EXPENSE_STATUS_DRAFT, EXPENSE_STATUS_REJECTED);
    public static final List<String> EXPENSE_SUBMITTABLE_FROM = List.of(
            EXPENSE_STATUS_DRAFT, EXPENSE_STATUS_REJECTED);
    public static final List<String> EXPENSE_CONFIRMABLE_FROM = List.of(EXPENSE_STATUS_SUBMITTED);
    public static final List<String> EXPENSE_REJECTABLE_FROM = List.of(EXPENSE_STATUS_SUBMITTED);
    public static final List<String> EXPENSE_CANCELLABLE_FROM = List.of(
            EXPENSE_STATUS_DRAFT, EXPENSE_STATUS_SUBMITTED, EXPENSE_STATUS_REJECTED);

    // ------------------------------------------------------------ 费用归集状态（费用侧 gad10_collect_status）
    public static final String COLLECT_PENDING = "PENDING";
    public static final String COLLECT_SYNCED = "SYNCED";
    public static final String COLLECT_FAILED = "FAILED";
    public static final String COLLECT_REVERSED = "REVERSED";
    public static final List<String> COLLECT_STATUSES = List.of(
            COLLECT_PENDING, COLLECT_SYNCED, COLLECT_FAILED, COLLECT_REVERSED);
    /** 已归集成功/已冲销：费用禁止编辑与流转。 */
    public static final List<String> COLLECT_LOCKED_STATUSES = List.of(COLLECT_SYNCED, COLLECT_REVERSED);
    /** 允许发起/重试归集与回写结果的费用归集状态。 */
    public static final List<String> COLLECT_RETRYABLE_STATUSES = List.of(COLLECT_PENDING, COLLECT_FAILED);

    // ------------------------------------------------------------ 归集交接记录（sync_log.sync_status）
    public static final String SYNC_STATUS_PENDING = "PENDING";
    public static final String SYNC_STATUS_SUCCESS = "SUCCESS";
    public static final String SYNC_STATUS_FAILED = "FAILED";
    public static final String SYNC_STATUS_REVERSED = "REVERSED";
    public static final List<String> SYNC_STATUSES = List.of(
            SYNC_STATUS_PENDING, SYNC_STATUS_SUCCESS, SYNC_STATUS_FAILED, SYNC_STATUS_REVERSED);
    public static final List<String> SYNC_RETRYABLE_STATUSES = List.of(
            SYNC_STATUS_PENDING, SYNC_STATUS_FAILED);
    public static final String SYNC_KEY_PREFIX = "GAD-MEETING-EXPENSE-";
    public static final String SYNC_TARGET_MODULE = "GAD-10";

    // ------------------------------------------------------------ 默认说明/原因
    public static final String DEFAULT_MINUTES_CREATE_REASON = "创建会议纪要";
    public static final String DEFAULT_MINUTES_UPDATE_REASON = "修订会议纪要";
    public static final String DEFAULT_MINUTES_CONFIRM_REASON = "确认会议纪要";
    public static final String DEFAULT_MINUTES_PUBLISH_REASON = "发布会议纪要";
    public static final String DEFAULT_MINUTES_ARCHIVE_REASON = "归档会议纪要";
    public static final String DEFAULT_RESOLUTION_CREATE_REASON = "创建会议决议事项";
    public static final String DEFAULT_RESOLUTION_UPDATE_REASON = "编辑会议决议事项";
    public static final String DEFAULT_RESOLUTION_TRACK_REASON = "更新会议决议进度";
    public static final String DEFAULT_RESOLUTION_OVERDUE_REASON = "标记会议决议逾期";
    public static final String DEFAULT_EXPENSE_CREATE_REASON = "创建会议费用登记";
    public static final String DEFAULT_EXPENSE_UPDATE_REASON = "编辑会议费用登记";
    public static final String DEFAULT_EXPENSE_LINE_REASON = "维护会议费用明细";
    public static final String DEFAULT_EXPENSE_SUBMIT_REASON = "提交会议费用登记";
    public static final String DEFAULT_EXPENSE_CONFIRM_REASON = "确认会议费用登记";
    public static final String DEFAULT_EXPENSE_COLLECT_TRIGGER_REASON = "发起会议费用归集";
    public static final String DEFAULT_EXPENSE_COLLECT_SUCCESS_REASON = "会议费用归集成功";
    public static final String DEFAULT_EXPENSE_REVERSE_PREFIX = "冲销：";

    // ------------------------------------------------------------ 长度与边界
    public static final int TITLE_MAX_LEN = 255;
    public static final int CHANGE_REASON_MAX_LEN = 1000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int RESOLUTION_CONTENT_MAX_LEN = 20000;
    public static final int PROGRESS_NOTE_MAX_LEN = 2000;
    public static final int ISSUE_MAX_LEN = 2000;
    public static final int NEXT_ACTION_MAX_LEN = 2000;
    public static final int COMPLETION_NOTE_MAX_LEN = 2000;
    public static final int EXPENSE_DESCRIPTION_MAX_LEN = 1000;
    public static final int LINE_ITEM_MAX_LEN = 200;
    public static final int LINE_DESCRIPTION_MAX_LEN = 1000;
    public static final int UNIT_CODE_MAX_LEN = 32;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int REMARK_MAX_LEN = 500;
    public static final int RESULT_MESSAGE_MAX_LEN = 2000;
    public static final int SYNC_KEY_MAX_LEN = 128;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
}
