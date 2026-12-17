package com.bory.gad.dorm.residence.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-06 批次6B 住宿业务常量：发号类型、状态机、枚举与默认原因。
 *
 * <p>状态矩阵：
 * <ul>
 *   <li>住宿申请：DRAFT→SUBMITTED/CANCELLED；SUBMITTED→CONFIRMED/REJECTED/DRAFT(RETURNED)/CANCELLED；
 *       CONFIRMED→ALLOCATED/CANCELLED；REJECTED→SUBMITTED/CANCELLED；ALLOCATED/CANCELLED 终态；</li>
 *   <li>入住分配：RESERVED→CHECKED_IN/CANCELLED；CHECKED_IN→CHECKED_OUT/TERMINATED；其余终态；</li>
 *   <li>调宿：DRAFT→SUBMITTED/CANCELLED；SUBMITTED→CONFIRMED/REJECTED/DRAFT(退回)/CANCELLED；
 *       CONFIRMED→COMPLETED/CANCELLED；REJECTED→SUBMITTED/CANCELLED；COMPLETED/CANCELLED 终态；</li>
 *   <li>退宿：DRAFT→SUBMITTED/CANCELLED；SUBMITTED→CONFIRMED/REJECTED/CANCELLED；
 *       CONFIRMED→COMPLETED/CANCELLED；REJECTED→SUBMITTED/CANCELLED；COMPLETED/CANCELLED 终态。</li>
 * </ul>
 */
public final class DormResidenceConstants {

    private DormResidenceConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 业务历史）
    public static final String BIZ_APPLICATION = "GAD_DORM_APPLICATION";
    public static final String BIZ_ALLOCATION = "GAD_DORM_ALLOCATION";
    public static final String BIZ_HANDOVER = "GAD_DORM_HANDOVER";
    public static final String BIZ_TRANSFER = "GAD_DORM_TRANSFER";
    public static final String BIZ_CHECKOUT = "GAD_DORM_CHECKOUT";
    public static final String BIZ_CHECKOUT_ITEM = "GAD_DORM_CHECKOUT_ITEM";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.business_type）
    public static final String NUMBER_APPLICATION = "GAD_DORM_APPLICATION";
    public static final String NUMBER_ALLOCATION = "GAD_DORM_ALLOCATION";
    public static final String NUMBER_HANDOVER = "GAD_DORM_HANDOVER";
    public static final String NUMBER_TRANSFER = "GAD_DORM_TRANSFER";
    public static final String NUMBER_CHECKOUT = "GAD_DORM_CHECKOUT";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_CHECKIN = "CHECK_IN";
    public static final String ACTION_TERMINATE = "TERMINATE";
    public static final String ACTION_COMPLETE = "COMPLETE";
    public static final String ACTION_ALLOCATE = "ALLOCATE";
    public static final String ACTION_REPLACE = "REPLACE";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_CHECK = "CHECK";

    // ------------------------------------------------------------ 住宿申请
    public static final String APPLICATION_TYPE_NEW = "NEW";
    public static final String APPLICATION_TYPE_RENEW = "RENEW";
    public static final String APPLICATION_TYPE_CHANGE = "CHANGE";
    public static final List<String> APPLICATION_TYPES = List.of(
            APPLICATION_TYPE_NEW, APPLICATION_TYPE_RENEW, APPLICATION_TYPE_CHANGE);

    public static final String APPLICATION_STATUS_DRAFT = "DRAFT";
    public static final String APPLICATION_STATUS_SUBMITTED = "SUBMITTED";
    public static final String APPLICATION_STATUS_CONFIRMED = "CONFIRMED";
    public static final String APPLICATION_STATUS_REJECTED = "REJECTED";
    public static final String APPLICATION_STATUS_CANCELLED = "CANCELLED";
    public static final String APPLICATION_STATUS_ALLOCATED = "ALLOCATED";
    public static final List<String> APPLICATION_STATUSES = List.of(
            APPLICATION_STATUS_DRAFT, APPLICATION_STATUS_SUBMITTED, APPLICATION_STATUS_CONFIRMED,
            APPLICATION_STATUS_REJECTED, APPLICATION_STATUS_CANCELLED, APPLICATION_STATUS_ALLOCATED);

    public static final String REVIEW_RESULT_APPROVED = "APPROVED";
    public static final String REVIEW_RESULT_REJECTED = "REJECTED";
    public static final String REVIEW_RESULT_RETURNED = "RETURNED";
    public static final List<String> REVIEW_RESULTS = List.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED, REVIEW_RESULT_RETURNED);

    // ------------------------------------------------------------ 入住分配
    public static final String ALLOCATION_TYPE_NORMAL = "NORMAL";
    public static final String ALLOCATION_TYPE_TEMPORARY = "TEMPORARY";
    public static final String ALLOCATION_TYPE_EMERGENCY = "EMERGENCY";
    public static final List<String> ALLOCATION_TYPES = List.of(
            ALLOCATION_TYPE_NORMAL, ALLOCATION_TYPE_TEMPORARY, ALLOCATION_TYPE_EMERGENCY);

    public static final String ALLOCATION_STATUS_RESERVED = "RESERVED";
    public static final String ALLOCATION_STATUS_CHECKED_IN = "CHECKED_IN";
    public static final String ALLOCATION_STATUS_CHECKED_OUT = "CHECKED_OUT";
    public static final String ALLOCATION_STATUS_CANCELLED = "CANCELLED";
    public static final String ALLOCATION_STATUS_TERMINATED = "TERMINATED";
    public static final List<String> ALLOCATION_STATUSES = List.of(
            ALLOCATION_STATUS_RESERVED, ALLOCATION_STATUS_CHECKED_IN,
            ALLOCATION_STATUS_CHECKED_OUT, ALLOCATION_STATUS_CANCELLED,
            ALLOCATION_STATUS_TERMINATED);
    public static final List<String> ALLOCATION_ACTIVE_STATUSES = List.of(
            ALLOCATION_STATUS_RESERVED, ALLOCATION_STATUS_CHECKED_IN);

    // ------------------------------------------------------------ 住宿人员关系历史
    public static final String RELATION_CHECK_IN = "CHECK_IN";
    public static final String RELATION_TRANSFER = "TRANSFER";
    public static final String RELATION_CHECK_OUT = "CHECK_OUT";
    public static final String RELATION_REASSIGN = "REASSIGN";
    public static final List<String> RELATION_TYPES = List.of(
            RELATION_CHECK_IN, RELATION_TRANSFER, RELATION_CHECK_OUT, RELATION_REASSIGN);

    // ------------------------------------------------------------ 入住交接
    public static final Integer FLAG_NO = 0;
    public static final Integer FLAG_YES = 1;
    public static final String HANDOVER_STATUS_PENDING = "PENDING";
    public static final String HANDOVER_STATUS_CONFIRMED = "CONFIRMED";

    // ------------------------------------------------------------ 调宿
    public static final String TRANSFER_STATUS_DRAFT = "DRAFT";
    public static final String TRANSFER_STATUS_SUBMITTED = "SUBMITTED";
    public static final String TRANSFER_STATUS_CONFIRMED = "CONFIRMED";
    public static final String TRANSFER_STATUS_REJECTED = "REJECTED";
    public static final String TRANSFER_STATUS_CANCELLED = "CANCELLED";
    public static final String TRANSFER_STATUS_COMPLETED = "COMPLETED";
    public static final List<String> TRANSFER_STATUSES = List.of(
            TRANSFER_STATUS_DRAFT, TRANSFER_STATUS_SUBMITTED, TRANSFER_STATUS_CONFIRMED,
            TRANSFER_STATUS_REJECTED, TRANSFER_STATUS_CANCELLED, TRANSFER_STATUS_COMPLETED);

    // ------------------------------------------------------------ 退宿
    public static final String CHECKOUT_STATUS_DRAFT = "DRAFT";
    public static final String CHECKOUT_STATUS_SUBMITTED = "SUBMITTED";
    public static final String CHECKOUT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String CHECKOUT_STATUS_REJECTED = "REJECTED";
    public static final String CHECKOUT_STATUS_CANCELLED = "CANCELLED";
    public static final String CHECKOUT_STATUS_COMPLETED = "COMPLETED";
    public static final List<String> CHECKOUT_STATUSES = List.of(
            CHECKOUT_STATUS_DRAFT, CHECKOUT_STATUS_SUBMITTED, CHECKOUT_STATUS_CONFIRMED,
            CHECKOUT_STATUS_REJECTED, CHECKOUT_STATUS_CANCELLED, CHECKOUT_STATUS_COMPLETED);
    public static final List<String> CHECKOUT_ACTIVE_STATUSES = List.of(
            CHECKOUT_STATUS_DRAFT, CHECKOUT_STATUS_SUBMITTED, CHECKOUT_STATUS_CONFIRMED);
    public static final List<String> CHECKOUT_CONFIRM_RESULTS = List.of(
            REVIEW_RESULT_APPROVED, REVIEW_RESULT_REJECTED);

    public static final String INSPECTION_PENDING = "PENDING";
    public static final String INSPECTION_PASSED = "PASSED";
    public static final String INSPECTION_FAILED = "FAILED";
    public static final String INSPECTION_WAIVED = "WAIVED";
    public static final List<String> ROOM_INSPECTION_STATUSES = List.of(
            INSPECTION_PENDING, INSPECTION_PASSED, INSPECTION_FAILED, INSPECTION_WAIVED);

    // ------------------------------------------------------------ 退宿物品明细
    public static final String ITEM_TYPE_KEY = "KEY";
    public static final String ITEM_TYPE_CARD = "CARD";
    public static final String ITEM_TYPE_FURNITURE = "FURNITURE";
    public static final String ITEM_TYPE_APPLIANCE = "APPLIANCE";
    public static final String ITEM_TYPE_OTHER = "OTHER";
    public static final List<String> CHECKOUT_ITEM_TYPES = List.of(
            ITEM_TYPE_KEY, ITEM_TYPE_CARD, ITEM_TYPE_FURNITURE, ITEM_TYPE_APPLIANCE, ITEM_TYPE_OTHER);

    public static final String ITEM_CONDITION_NORMAL = "NORMAL";
    public static final String ITEM_CONDITION_DAMAGED = "DAMAGED";
    public static final String ITEM_CONDITION_LOST = "LOST";
    public static final String ITEM_CONDITION_NOT_APPLICABLE = "NOT_APPLICABLE";
    public static final List<String> CHECKOUT_ITEM_CONDITIONS = List.of(
            ITEM_CONDITION_NORMAL, ITEM_CONDITION_DAMAGED, ITEM_CONDITION_LOST, ITEM_CONDITION_NOT_APPLICABLE);

    // ------------------------------------------------------------ 状态流转矩阵
    private static final Map<String, Set<String>> APPLICATION_TRANSITIONS = Map.of(
            APPLICATION_STATUS_DRAFT, Set.of(APPLICATION_STATUS_SUBMITTED, APPLICATION_STATUS_CANCELLED),
            APPLICATION_STATUS_SUBMITTED, Set.of(APPLICATION_STATUS_CONFIRMED, APPLICATION_STATUS_REJECTED,
                    APPLICATION_STATUS_DRAFT, APPLICATION_STATUS_CANCELLED),
            APPLICATION_STATUS_CONFIRMED, Set.of(APPLICATION_STATUS_ALLOCATED, APPLICATION_STATUS_CANCELLED),
            APPLICATION_STATUS_REJECTED, Set.of(APPLICATION_STATUS_SUBMITTED, APPLICATION_STATUS_CANCELLED),
            APPLICATION_STATUS_CANCELLED, Set.of(),
            APPLICATION_STATUS_ALLOCATED, Set.of());

    private static final Map<String, Set<String>> ALLOCATION_TRANSITIONS = Map.of(
            ALLOCATION_STATUS_RESERVED, Set.of(ALLOCATION_STATUS_CHECKED_IN, ALLOCATION_STATUS_CANCELLED),
            ALLOCATION_STATUS_CHECKED_IN, Set.of(ALLOCATION_STATUS_CHECKED_OUT, ALLOCATION_STATUS_TERMINATED),
            ALLOCATION_STATUS_CHECKED_OUT, Set.of(),
            ALLOCATION_STATUS_CANCELLED, Set.of(),
            ALLOCATION_STATUS_TERMINATED, Set.of());

    private static final Map<String, Set<String>> TRANSFER_TRANSITIONS = Map.of(
            TRANSFER_STATUS_DRAFT, Set.of(TRANSFER_STATUS_SUBMITTED, TRANSFER_STATUS_CANCELLED),
            TRANSFER_STATUS_SUBMITTED, Set.of(TRANSFER_STATUS_CONFIRMED, TRANSFER_STATUS_REJECTED,
                    TRANSFER_STATUS_DRAFT, TRANSFER_STATUS_CANCELLED),
            TRANSFER_STATUS_CONFIRMED, Set.of(TRANSFER_STATUS_COMPLETED, TRANSFER_STATUS_CANCELLED),
            TRANSFER_STATUS_REJECTED, Set.of(TRANSFER_STATUS_SUBMITTED, TRANSFER_STATUS_CANCELLED),
            TRANSFER_STATUS_COMPLETED, Set.of(),
            TRANSFER_STATUS_CANCELLED, Set.of());

    private static final Map<String, Set<String>> CHECKOUT_TRANSITIONS = Map.of(
            CHECKOUT_STATUS_DRAFT, Set.of(CHECKOUT_STATUS_SUBMITTED, CHECKOUT_STATUS_CANCELLED),
            CHECKOUT_STATUS_SUBMITTED, Set.of(CHECKOUT_STATUS_CONFIRMED, CHECKOUT_STATUS_REJECTED,
                    CHECKOUT_STATUS_CANCELLED),
            CHECKOUT_STATUS_CONFIRMED, Set.of(CHECKOUT_STATUS_COMPLETED, CHECKOUT_STATUS_CANCELLED),
            CHECKOUT_STATUS_REJECTED, Set.of(CHECKOUT_STATUS_SUBMITTED, CHECKOUT_STATUS_CANCELLED),
            CHECKOUT_STATUS_COMPLETED, Set.of(),
            CHECKOUT_STATUS_CANCELLED, Set.of());

    public static boolean canTransitApplication(String from, String to) {
        return allowed(APPLICATION_TRANSITIONS, from, to);
    }

    public static boolean canTransitAllocation(String from, String to) {
        return allowed(ALLOCATION_TRANSITIONS, from, to);
    }

    public static boolean canTransitTransfer(String from, String to) {
        return allowed(TRANSFER_TRANSITIONS, from, to);
    }

    public static boolean canTransitCheckout(String from, String to) {
        return allowed(CHECKOUT_TRANSITIONS, from, to);
    }

    private static boolean allowed(Map<String, Set<String>> matrix, String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = matrix.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int EMPLOYEE_NAME_MAX_LEN = 128;
    public static final int DEPARTMENT_NAME_MAX_LEN = 128;
    public static final int EMPLOYEE_TYPE_MAX_LEN = 32;
    public static final int GENDER_MAX_LEN = 16;
    public static final int REASON_MAX_LEN = 1000;
    public static final int CONTACT_MAX_LEN = 128;
    public static final int MOBILE_MAX_LEN = 64;
    public static final int COMMENT_MAX_LEN = 1000;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int ROOM_CONDITION_MAX_LEN = 2000;
    public static final int DAMAGE_DESCRIPTION_MAX_LEN = 2000;
    public static final int ITEM_NAME_MAX_LEN = 128;
    public static final int INSPECTION_NOTE_MAX_LEN = 1000;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_APPLICATION_CREATE_REASON = "创建住宿申请";
    public static final String DEFAULT_APPLICATION_UPDATE_REASON = "修改住宿申请";
    public static final String DEFAULT_APPLICATION_SUBMIT_REASON = "提交住宿申请";
    public static final String DEFAULT_APPLICATION_CONFIRM_REASON = "人工确认住宿申请";
    public static final String DEFAULT_APPLICATION_CANCEL_REASON = "取消住宿申请";
    public static final String DEFAULT_ALLOCATION_CREATE_REASON = "创建入住分配";
    public static final String DEFAULT_ALLOCATION_CHECKIN_REASON = "办理入住";
    public static final String DEFAULT_ALLOCATION_CANCEL_REASON = "取消入住分配";
    public static final String DEFAULT_ALLOCATION_TERMINATE_REASON = "终止入住";
    public static final String DEFAULT_HANDOVER_CREATE_REASON = "创建入住交接";
    public static final String DEFAULT_HANDOVER_CONFIRM_REASON = "员工确认入住交接";
    public static final String DEFAULT_TRANSFER_CREATE_REASON = "创建调宿申请";
    public static final String DEFAULT_TRANSFER_UPDATE_REASON = "修改调宿申请";
    public static final String DEFAULT_TRANSFER_SUBMIT_REASON = "提交调宿申请";
    public static final String DEFAULT_TRANSFER_CONFIRM_REASON = "确认调宿申请";
    public static final String DEFAULT_TRANSFER_CANCEL_REASON = "取消调宿申请";
    public static final String DEFAULT_TRANSFER_COMPLETE_REASON = "完成调宿";
    public static final String DEFAULT_CHECKOUT_CREATE_REASON = "创建退宿申请";
    public static final String DEFAULT_CHECKOUT_UPDATE_REASON = "修改退宿申请";
    public static final String DEFAULT_CHECKOUT_SUBMIT_REASON = "提交退宿申请";
    public static final String DEFAULT_CHECKOUT_CONFIRM_REASON = "确认退宿申请";
    public static final String DEFAULT_CHECKOUT_CANCEL_REASON = "取消退宿申请";
    public static final String DEFAULT_CHECKOUT_COMPLETE_REASON = "完成退宿";
    public static final String DEFAULT_CHECKOUT_ITEM_CHECK_REASON = "核对退宿物品";
    public static final String DEFAULT_CHECKOUT_ITEM_REPLACE_REASON = "维护退宿物品明细";
    public static final String DEFAULT_CHECKOUT_ITEM_DELETE_REASON = "删除退宿物品明细";
}
