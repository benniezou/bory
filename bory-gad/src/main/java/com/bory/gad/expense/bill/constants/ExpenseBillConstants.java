package com.bory.gad.expense.bill.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-10 批次8A 费用单/费用明细/费用调整常量与状态机。
 *
 * <p>费用单状态：
 * <ul>
 *   <li>DRAFT →(submit) SUBMITTED；</li>
 *   <li>SUBMITTED →(approve) CONFIRMED / (reject) REJECTED / (return) DRAFT；</li>
 *   <li>DRAFT/SUBMITTED/REJECTED →(cancel) CANCELLED；</li>
 *   <li>CONFIRMED →(post) POSTED →(close) CLOSED；</li>
 *   <li>仅 DRAFT 可编辑；已确认/过账/关闭后不可直接修改金额，须走调整冲销。</li>
 * </ul>
 *
 * <p>调整单状态：DRAFT →(confirm) CONFIRMED →(post) POSTED；DRAFT/CONFIRMED →(cancel) CANCELLED。
 */
public final class ExpenseBillConstants {

    private ExpenseBillConstants() {
    }

    // ------------------------------------------------------------ 业务类型
    public static final String BIZ_BILL = "GAD_EXPENSE";
    public static final String BIZ_BILL_LINE = "GAD_EXPENSE_LINE";
    public static final String BIZ_ADJUSTMENT = "GAD_EXPENSE_ADJUSTMENT";

    // ------------------------------------------------------------ 发号业务类型
    public static final String NUMBER_BILL = "GAD_EXPENSE";
    public static final String NUMBER_ADJUSTMENT = "GAD_EXPENSE_ADJUSTMENT";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_CREATE_SOURCE = "CREATE_SOURCE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_APPROVE = "APPROVE";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_RETURN = "RETURN";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_POST = "POST";
    public static final String ACTION_CLOSE = "CLOSE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_REPLACE = "REPLACE";

    // ------------------------------------------------------------ 费用类型
    public static final String EXPENSE_TYPE_DIRECT = "DIRECT";
    public static final String EXPENSE_TYPE_ALLOCATED = "ALLOCATED";
    public static final String EXPENSE_TYPE_ADJUSTMENT = "ADJUSTMENT";
    public static final List<String> EXPENSE_TYPES = List.of(
            EXPENSE_TYPE_DIRECT, EXPENSE_TYPE_ALLOCATED, EXPENSE_TYPE_ADJUSTMENT);

    // ------------------------------------------------------------ 费用单状态
    public static final String BILL_STATUS_DRAFT = "DRAFT";
    public static final String BILL_STATUS_SUBMITTED = "SUBMITTED";
    public static final String BILL_STATUS_CONFIRMED = "CONFIRMED";
    public static final String BILL_STATUS_REJECTED = "REJECTED";
    public static final String BILL_STATUS_CANCELLED = "CANCELLED";
    public static final String BILL_STATUS_POSTED = "POSTED";
    public static final String BILL_STATUS_CLOSED = "CLOSED";
    public static final List<String> BILL_STATUSES = List.of(
            BILL_STATUS_DRAFT, BILL_STATUS_SUBMITTED, BILL_STATUS_CONFIRMED,
            BILL_STATUS_REJECTED, BILL_STATUS_CANCELLED, BILL_STATUS_POSTED, BILL_STATUS_CLOSED);

    private static final Map<String, Set<String>> BILL_TRANSITIONS = Map.of(
            BILL_STATUS_DRAFT, Set.of(BILL_STATUS_SUBMITTED, BILL_STATUS_CANCELLED),
            BILL_STATUS_SUBMITTED, Set.of(BILL_STATUS_CONFIRMED, BILL_STATUS_REJECTED,
                    BILL_STATUS_DRAFT, BILL_STATUS_CANCELLED),
            BILL_STATUS_REJECTED, Set.of(BILL_STATUS_CANCELLED),
            BILL_STATUS_CONFIRMED, Set.of(BILL_STATUS_POSTED),
            BILL_STATUS_POSTED, Set.of(BILL_STATUS_CLOSED));

    public static boolean canBillTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = BILL_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isBillEditable(String status) {
        return BILL_STATUS_DRAFT.equals(status);
    }

    /** 允许登记调整/冲销的原费用单状态：已确认、已过账、已关闭。 */
    public static boolean isAdjustableBillStatus(String status) {
        return BILL_STATUS_CONFIRMED.equals(status)
                || BILL_STATUS_POSTED.equals(status)
                || BILL_STATUS_CLOSED.equals(status);
    }

    // ------------------------------------------------------------ 审核结果
    public static final String REVIEW_PENDING = "PENDING";
    public static final String REVIEW_APPROVED = "APPROVED";
    public static final String REVIEW_REJECTED = "REJECTED";
    public static final String REVIEW_RETURNED = "RETURNED";
    public static final List<String> REVIEW_RESULTS = List.of(
            REVIEW_PENDING, REVIEW_APPROVED, REVIEW_REJECTED, REVIEW_RETURNED);

    // ------------------------------------------------------------ 财务状态
    public static final String FINANCE_NOT_SENT = "NOT_SENT";
    public static final String FINANCE_PENDING = "PENDING";
    public static final String FINANCE_SUCCESS = "SUCCESS";
    public static final String FINANCE_FAILED = "FAILED";
    public static final String FINANCE_REVERSED = "REVERSED";
    public static final List<String> FINANCE_STATUSES = List.of(
            FINANCE_NOT_SENT, FINANCE_PENDING, FINANCE_SUCCESS, FINANCE_FAILED, FINANCE_REVERSED);

    // ------------------------------------------------------------ 调整类型
    public static final String ADJ_TYPE_REVERSAL = "REVERSAL";
    public static final String ADJ_TYPE_INCREASE = "INCREASE";
    public static final String ADJ_TYPE_DECREASE = "DECREASE";
    public static final String ADJ_TYPE_CORRECTION = "CORRECTION";
    public static final List<String> ADJUSTMENT_TYPES = List.of(
            ADJ_TYPE_REVERSAL, ADJ_TYPE_INCREASE, ADJ_TYPE_DECREASE, ADJ_TYPE_CORRECTION);

    // ------------------------------------------------------------ 调整单状态
    public static final String ADJ_STATUS_DRAFT = "DRAFT";
    public static final String ADJ_STATUS_CONFIRMED = "CONFIRMED";
    public static final String ADJ_STATUS_CANCELLED = "CANCELLED";
    public static final String ADJ_STATUS_POSTED = "POSTED";
    public static final List<String> ADJUSTMENT_STATUSES = List.of(
            ADJ_STATUS_DRAFT, ADJ_STATUS_CONFIRMED, ADJ_STATUS_CANCELLED, ADJ_STATUS_POSTED);

    private static final Map<String, Set<String>> ADJUSTMENT_TRANSITIONS = Map.of(
            ADJ_STATUS_DRAFT, Set.of(ADJ_STATUS_CONFIRMED, ADJ_STATUS_CANCELLED),
            ADJ_STATUS_CONFIRMED, Set.of(ADJ_STATUS_POSTED, ADJ_STATUS_CANCELLED));

    public static boolean canAdjustmentTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = ADJUSTMENT_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isAdjustmentEditable(String status) {
        return ADJ_STATUS_DRAFT.equals(status);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int TITLE_MAX_LEN = 255;
    public static final int SOURCE_DOMAIN_MAX_LEN = 32;
    public static final int SOURCE_TYPE_MAX_LEN = 48;
    public static final int SOURCE_NO_MAX_LEN = 64;
    public static final int SOURCE_EVENT_MAX_LEN = 128;
    public static final int CATEGORY_SNAPSHOT_MAX_LEN = 128;
    public static final int NAME_MAX_LEN = 128;
    public static final int SUPPLIER_NAME_MAX_LEN = 255;
    public static final int INVOICE_NO_MAX_LEN = 128;
    public static final int INVOICE_TYPE_MAX_LEN = 32;
    public static final int DESCRIPTION_MAX_LEN = 2000;
    public static final int REVIEW_COMMENT_MAX_LEN = 1000;
    public static final int FINANCE_DOC_NO_MAX_LEN = 128;
    public static final int LINE_DESC_MAX_LEN = 1000;
    public static final int UNIT_CODE_MAX_LEN = 32;
    public static final int COST_CENTER_MAX_LEN = 64;
    public static final int PROJECT_CODE_MAX_LEN = 64;
    public static final int LINE_REMARK_MAX_LEN = 1000;
    public static final int ADJUSTMENT_REASON_MAX_LEN = 2000;
    public static final int CURRENCY_LENGTH = 3;
    public static final int AMOUNT_MAX_SCALE = 6;
    public static final int TAX_RATE_MAX_SCALE = 4;
    public static final int EXCHANGE_RATE_MAX_SCALE = 10;
    public static final int REASON_MAX_LEN = 500;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_BILL_CREATE_REASON = "创建行政费用单";
    public static final String DEFAULT_BILL_SOURCE_CREATE_REASON = "来源归集创建行政费用单";
    public static final String DEFAULT_BILL_UPDATE_REASON = "修改行政费用单";
    public static final String DEFAULT_BILL_SUBMIT_REASON = "提交行政费用单";
    public static final String DEFAULT_BILL_APPROVE_REASON = "审核通过行政费用单";
    public static final String DEFAULT_BILL_REJECT_REASON = "驳回行政费用单";
    public static final String DEFAULT_BILL_RETURN_REASON = "退回行政费用单";
    public static final String DEFAULT_BILL_CANCEL_REASON = "作废行政费用单";
    public static final String DEFAULT_BILL_POST_REASON = "过账行政费用单";
    public static final String DEFAULT_BILL_CLOSE_REASON = "关闭行政费用单";
    public static final String DEFAULT_LINE_ADD_REASON = "新增行政费用明细";
    public static final String DEFAULT_LINE_UPDATE_REASON = "修改行政费用明细";
    public static final String DEFAULT_LINE_DELETE_REASON = "删除行政费用明细";
    public static final String DEFAULT_LINE_REPLACE_REASON = "整体替换行政费用明细";
    public static final String DEFAULT_ADJ_CREATE_REASON = "创建行政费用调整单";
    public static final String DEFAULT_ADJ_UPDATE_REASON = "修改行政费用调整单";
    public static final String DEFAULT_ADJ_CONFIRM_REASON = "确认行政费用调整单";
    public static final String DEFAULT_ADJ_POST_REASON = "过账行政费用调整单";
    public static final String DEFAULT_ADJ_CANCEL_REASON = "取消行政费用调整单";
}
