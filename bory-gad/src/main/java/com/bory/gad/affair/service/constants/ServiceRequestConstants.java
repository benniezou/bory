package com.bory.gad.affair.service.constants;

import java.util.Arrays;
import java.util.List;

/** 行政服务申请/明细/处理记录/评价状态与动作码（GAD-09.3 / 09.4 / 09.5）。 */
public final class ServiceRequestConstants {

    public static final String STATUS_DRAFT = "DRAFT";

    public static final String STATUS_SUBMITTED = "SUBMITTED";

    public static final String STATUS_ACCEPTED = "ACCEPTED";

    public static final String STATUS_PROCESSING = "PROCESSING";

    public static final String STATUS_WAITING_CONFIRM = "WAITING_CONFIRM";

    public static final String STATUS_COMPLETED = "COMPLETED";

    public static final String STATUS_REJECTED = "REJECTED";

    public static final String STATUS_WITHDRAWN = "WITHDRAWN";

    public static final String STATUS_CANCELLED = "CANCELLED";

    public static final List<String> ALL_STATUSES = Arrays.asList(STATUS_DRAFT, STATUS_SUBMITTED,
            STATUS_ACCEPTED, STATUS_PROCESSING, STATUS_WAITING_CONFIRM, STATUS_COMPLETED,
            STATUS_REJECTED, STATUS_WITHDRAWN, STATUS_CANCELLED);

    /** 允许取消的状态集合（草稿/已提交/已受理/处理中）。 */
    public static final List<String> CANCELLABLE_STATUSES = Arrays.asList(STATUS_DRAFT, STATUS_SUBMITTED,
            STATUS_ACCEPTED, STATUS_PROCESSING);

    public static final String REVIEW_PENDING = "PENDING";

    public static final String REVIEW_APPROVED = "APPROVED";

    public static final String REVIEW_REJECTED = "REJECTED";

    public static final String REVIEW_RETURNED = "RETURNED";

    public static final String PRIORITY_LOW = "LOW";

    public static final String PRIORITY_NORMAL = "NORMAL";

    public static final String PRIORITY_HIGH = "HIGH";

    public static final String PRIORITY_URGENT = "URGENT";

    public static final List<String> ALL_PRIORITIES = Arrays.asList(PRIORITY_LOW, PRIORITY_NORMAL,
            PRIORITY_HIGH, PRIORITY_URGENT);

    public static final String LINE_STATUS_PENDING = "PENDING";

    public static final String LINE_STATUS_ACCEPTED = "ACCEPTED";

    public static final String LINE_STATUS_REJECTED = "REJECTED";

    public static final String LINE_STATUS_COMPLETED = "COMPLETED";

    public static final String HANDLING_ACCEPT = "ACCEPT";

    public static final String HANDLING_ASSIGN = "ASSIGN";

    public static final String HANDLING_TRANSFER = "TRANSFER";

    public static final String HANDLING_PROCESS = "PROCESS";

    public static final String HANDLING_WAIT = "WAIT";

    public static final String HANDLING_COMPLETE = "COMPLETE";

    public static final String HANDLING_REOPEN = "REOPEN";

    public static final String ACTION_VIEW = "VIEW";

    public static final String ACTION_CREATE = "CREATE";

    public static final String ACTION_EDIT = "EDIT";

    public static final String ACTION_SUBMIT = "SUBMIT";

    public static final String ACTION_ACCEPT = "ACCEPT";

    public static final String ACTION_REJECT = "REJECT";

    public static final String ACTION_ASSIGN = "ASSIGN";

    public static final String ACTION_TRANSFER = "TRANSFER";

    public static final String ACTION_PROCESS = "PROCESS";

    public static final String ACTION_WAIT = "WAIT";

    public static final String ACTION_COMPLETE = "COMPLETE";

    public static final String ACTION_CONFIRM = "CONFIRM";

    public static final String ACTION_REOPEN = "REOPEN";

    public static final String ACTION_WITHDRAW = "WITHDRAW";

    public static final String ACTION_CANCEL = "CANCEL";

    public static final String ACTION_EVALUATE = "EVALUATE";

    /** 业务类型（状态日志/审核留痕/幂等业务类型）。 */
    public static final String BIZ_TYPE = "GAD_SERVICE_REQUEST";

    /** 申请单编号规则标识（sys_number_rule.rule_code = GAD_SERVICE_REQUEST）。 */
    public static final String NUMBER_REQUEST = "GAD_SERVICE_REQUEST";

    /** 处理记录编号规则标识（sys_number_rule.rule_code = GAD_SERVICE_HANDLING）。 */
    public static final String NUMBER_HANDLING = "GAD_SERVICE_HANDLING";

    private ServiceRequestConstants() {
    }
}
