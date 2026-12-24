package com.bory.gad.dorm.fee.constants;

import com.bory.gad.dorm.residence.constants.DormResidenceConstants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-06 批次6D 宿舍收费与费用归集常量：发号类型、枚举、状态机、归集协议默认值。
 *
 * <p>收费规则状态矩阵（仅 DRAFT 可编辑，rule_code 不可变）：
 * <ul>
 *   <li>DRAFT →(启用) ACTIVE；</li>
 *   <li>ACTIVE →(停用) INACTIVE；</li>
 *   <li>INACTIVE →(重新启用) ACTIVE。</li>
 * </ul>
 *
 * <p>账单状态矩阵（仅 DRAFT 可编辑主信息与维护明细）：
 * <ul>
 *   <li>DRAFT →(confirm) CONFIRMED，或 void → VOID；</li>
 *   <li>CONFIRMED →(issue) ISSUED，或 void → VOID；</li>
 *   <li>ISSUED →(recordPayment) PARTIAL_PAID/PAID，或 void → VOID；</li>
 *   <li>PARTIAL_PAID →(recordPayment) PARTIAL_PAID/PAID，或 void → VOID；</li>
 *   <li>PAID 终态（不可作废、不可再收款）；VOID 终态（不可再编辑/收款/归集）。</li>
 * </ul>
 *
 * <p>归集协议（GAD-10 尚未落地）：sync_key 固定 {@code GAD-DORM-BILL-{billId}}；
 * trigger 仅允许账单 CONFIRMED/ISSUED/PARTIAL_PAID/PAID 且归集状态 PENDING/FAILED，
 * 已有 PENDING/FAILED 交接记录复用并 attempt+1，成功回写仅 SUCCESS/SYNCED，冲销仅 SUCCESS/SYNCED。
 */
public final class DormFeeConstants {

    private DormFeeConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_FEE_RULE = "GAD_DORM_FEE_RULE";
    public static final String BIZ_BILL = "GAD_DORM_BILL";
    public static final String BIZ_BILL_LINE = "GAD_DORM_BILL_LINE";
    public static final String BIZ_EXPENSE_SYNC = "GAD_DORM_EXPENSE_SYNC";

    // ------------------------------------------------------------ 发号业务类型（sys_number_rule.business_type）
    public static final String NUMBER_BILL = "GAD_DORM_BILL";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS_CHANGE = "STATUS_CHANGE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_ISSUE = "ISSUE";
    public static final String ACTION_PAYMENT = "PAYMENT";
    public static final String ACTION_VOID = "VOID";
    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_REPLACE = "REPLACE";
    public static final String ACTION_SYNC_TRIGGER = "SYNC_TRIGGER";
    public static final String ACTION_SYNC_RETRY = "SYNC_RETRY";
    public static final String ACTION_SYNC_SUCCESS = "SYNC_SUCCESS";
    public static final String ACTION_SYNC_FAIL = "SYNC_FAIL";
    public static final String ACTION_SYNC_REVERSE = "SYNC_REVERSE";

    // ------------------------------------------------------------ 收费类型
    public static final String FEE_TYPE_RENT = "RENT";
    public static final String FEE_TYPE_SERVICE = "SERVICE";
    public static final String FEE_TYPE_WATER = "WATER";
    public static final String FEE_TYPE_ELECTRIC = "ELECTRIC";
    public static final String FEE_TYPE_INTERNET = "INTERNET";
    public static final String FEE_TYPE_OTHER = "OTHER";
    public static final List<String> FEE_TYPES = List.of(
            FEE_TYPE_RENT, FEE_TYPE_SERVICE, FEE_TYPE_WATER, FEE_TYPE_ELECTRIC,
            FEE_TYPE_INTERNET, FEE_TYPE_OTHER);

    // ------------------------------------------------------------ 计费方式
    public static final String CHARGE_METHOD_MONTHLY = "MONTHLY";
    public static final String CHARGE_METHOD_DAILY = "DAILY";
    public static final String CHARGE_METHOD_FIXED = "FIXED";
    public static final String CHARGE_METHOD_METERED = "METERED";
    public static final List<String> CHARGE_METHODS = List.of(
            CHARGE_METHOD_MONTHLY, CHARGE_METHOD_DAILY, CHARGE_METHOD_FIXED, CHARGE_METHOD_METERED);

    // ------------------------------------------------------------ 收费规则状态
    public static final String RULE_STATUS_DRAFT = "DRAFT";
    public static final String RULE_STATUS_ACTIVE = "ACTIVE";
    public static final String RULE_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> RULE_STATUSES = List.of(
            RULE_STATUS_DRAFT, RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE);
    private static final Map<String, Set<String>> RULE_TRANSITIONS = Map.of(
            RULE_STATUS_DRAFT, Set.of(RULE_STATUS_ACTIVE),
            RULE_STATUS_ACTIVE, Set.of(RULE_STATUS_INACTIVE),
            RULE_STATUS_INACTIVE, Set.of(RULE_STATUS_ACTIVE));

    public static boolean canRuleTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = RULE_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isRuleEditable(String status) {
        return RULE_STATUS_DRAFT.equals(status);
    }

    // ------------------------------------------------------------ 账单状态
    public static final String BILL_STATUS_DRAFT = "DRAFT";
    public static final String BILL_STATUS_CONFIRMED = "CONFIRMED";
    public static final String BILL_STATUS_ISSUED = "ISSUED";
    public static final String BILL_STATUS_PARTIAL_PAID = "PARTIAL_PAID";
    public static final String BILL_STATUS_PAID = "PAID";
    public static final String BILL_STATUS_VOID = "VOID";
    public static final List<String> BILL_STATUSES = List.of(
            BILL_STATUS_DRAFT, BILL_STATUS_CONFIRMED, BILL_STATUS_ISSUED,
            BILL_STATUS_PARTIAL_PAID, BILL_STATUS_PAID, BILL_STATUS_VOID);
    /** 允许编辑主信息与维护明细的状态。 */
    public static final List<String> EDITABLE_BILL_STATUSES = List.of(BILL_STATUS_DRAFT);
    /** 允许作废的状态（PAID 不允许作废；已归集 SYNCED 须先冲销）。 */
    public static final List<String> VOIDABLE_BILL_STATUSES = List.of(
            BILL_STATUS_DRAFT, BILL_STATUS_CONFIRMED, BILL_STATUS_ISSUED, BILL_STATUS_PARTIAL_PAID);
    /** 允许登记收款的状态。 */
    public static final List<String> PAYABLE_BILL_STATUSES = List.of(
            BILL_STATUS_ISSUED, BILL_STATUS_PARTIAL_PAID);
    /** 允许发起/重试费用归集的账单状态。 */
    public static final List<String> SYNCABLE_BILL_STATUSES = List.of(
            BILL_STATUS_CONFIRMED, BILL_STATUS_ISSUED, BILL_STATUS_PARTIAL_PAID, BILL_STATUS_PAID);
    public static final List<String> TERMINAL_BILL_STATUSES = List.of(
            BILL_STATUS_PAID, BILL_STATUS_VOID);

    public static boolean isBillEditable(String status) {
        return status != null && EDITABLE_BILL_STATUSES.contains(status);
    }

    // ------------------------------------------------------------ 允许建账的入住分配状态（RESERVED/CANCELLED/TERMINATED 拒绝）
    public static final List<String> BILLABLE_ALLOCATION_STATUSES = List.of(
            DormResidenceConstants.ALLOCATION_STATUS_CHECKED_IN,
            DormResidenceConstants.ALLOCATION_STATUS_CHECKED_OUT);

    // ------------------------------------------------------------ 费用归集交接状态
    public static final String SYNC_STATUS_PENDING = "PENDING";
    public static final String SYNC_STATUS_SUCCESS = "SUCCESS";
    public static final String SYNC_STATUS_FAILED = "FAILED";
    public static final String SYNC_STATUS_REVERSED = "REVERSED";
    public static final List<String> SYNC_STATUSES = List.of(
            SYNC_STATUS_PENDING, SYNC_STATUS_SUCCESS, SYNC_STATUS_FAILED, SYNC_STATUS_REVERSED);
    /** 允许重试/成功回写/失败回写的交接状态。 */
    public static final List<String> SYNC_RETRYABLE_STATUSES = List.of(
            SYNC_STATUS_PENDING, SYNC_STATUS_FAILED);

    // ------------------------------------------------------------ 账单 GAD-10 归集状态
    public static final String COLLECT_PENDING = "PENDING";
    public static final String COLLECT_SYNCED = "SYNCED";
    public static final String COLLECT_FAILED = "FAILED";
    public static final String COLLECT_REVERSED = "REVERSED";
    public static final List<String> COLLECT_STATUSES = List.of(
            COLLECT_PENDING, COLLECT_SYNCED, COLLECT_FAILED, COLLECT_REVERSED);
    /** 允许发起归集/重试/成功回写/失败回写的账单归集状态。 */
    public static final List<String> COLLECT_RETRYABLE_STATUSES = List.of(
            COLLECT_PENDING, COLLECT_FAILED);

    // ------------------------------------------------------------ 归集协议
    public static final String SYNC_KEY_PREFIX = "GAD-DORM-BILL-";
    public static final String SYNC_TARGET_MODULE = "GAD-10";
    public static final String SYNC_SUCCESS_DEFAULT_MESSAGE = "SUCCESS";
    public static final String SYNC_REVERSE_PREFIX = "冲销：";

    // ------------------------------------------------------------ 账期格式 YYYY-MM
    public static final String BILLING_PERIOD_REGEX = "^\\d{4}-(0[1-9]|1[0-2])$";

    // ------------------------------------------------------------ 长度与边界
    public static final int RULE_CODE_MAX_LEN = 64;
    public static final int RULE_NAME_MAX_LEN = 128;
    public static final int UNIT_CODE_MAX_LEN = 32;
    public static final int CURRENCY_MAX_LEN = 8;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int EMPLOYEE_NAME_MAX_LEN = 128;
    public static final int FEE_DESC_MAX_LEN = 500;
    public static final int SNAPSHOT_MAX_LEN = 8000;
    public static final int REASON_MAX_LEN = 1000;
    public static final int RESULT_MESSAGE_MAX_LEN = 2000;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_RULE_CREATE_REASON = "创建宿舍收费标准";
    public static final String DEFAULT_RULE_UPDATE_REASON = "修改宿舍收费标准";
    public static final String DEFAULT_RULE_STATUS_REASON = "变更宿舍收费标准状态";
    public static final String DEFAULT_BILL_CREATE_REASON = "创建宿舍费用账单";
    public static final String DEFAULT_BILL_UPDATE_REASON = "修改宿舍费用账单";
    public static final String DEFAULT_BILL_CONFIRM_REASON = "确认宿舍费用账单";
    public static final String DEFAULT_BILL_ISSUE_REASON = "发布宿舍费用账单";
    public static final String DEFAULT_BILL_PAYMENT_REASON = "登记宿舍费用账单收款";
    public static final String DEFAULT_BILL_VOID_REASON = "作废宿舍费用账单";
    public static final String DEFAULT_LINE_ADD_REASON = "新增宿舍费用账单明细";
    public static final String DEFAULT_LINE_UPDATE_REASON = "修改宿舍费用账单明细";
    public static final String DEFAULT_LINE_DELETE_REASON = "删除宿舍费用账单明细";
    public static final String DEFAULT_LINE_REPLACE_REASON = "整体替换宿舍费用账单明细";
    public static final String DEFAULT_SYNC_TRIGGER_REASON = "发起宿舍费用归集";
    public static final String DEFAULT_SYNC_RE_TRIGGER_REASON = "重新发起宿舍费用归集";
    public static final String DEFAULT_SYNC_RETRY_REASON = "重试宿舍费用归集";
    public static final String DEFAULT_SYNC_SUCCESS_REASON = "宿舍费用归集成功";
    public static final String DEFAULT_SYNC_FAIL_REASON = "宿舍费用归集失败";
    public static final String DEFAULT_SYNC_REVERSE_REASON = "冲销宿舍费用归集";
}
