package com.bory.gad.expense.finance.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-10 批次8C 行政费用财务域常量与状态机：财务交接批次/明细、财务对账、异常记录、附件关联。
 *
 * <p>财务交接批次状态：
 * <ul>
 *   <li>CREATED →(validate) VALIDATING →(validate) READY；</li>
 *   <li>READY →(send) SENDING；FAILED/PARTIAL_FAILED →(send 重试) SENDING；</li>
 *   <li>SENDING →(result/明细回写) SUCCESS / PARTIAL_FAILED / FAILED；</li>
 *   <li>CREATED/VALIDATING/READY →(cancel) CANCELLED；</li>
 *   <li>SUCCESS/CANCELLED 为终态，不可再流转；重试复用 external_batch_id 不重复生成财务单据。</li>
 * </ul>
 *
 * <p>财务交接明细状态：PENDING → SUCCESS/FAILED/REJECTED；FAILED → PENDING/SUCCESS/REJECTED（重试）；
 * SUCCESS/REJECTED 为终态。仅批次处于 CREATED/VALIDATING/READY 时允许新增/移除明细。
 *
 * <p>财务对账状态：OPEN → CONFIRMED/CLOSED；CONFIRMED → CLOSED；CLOSED 终态。
 * 异常记录状态：OPEN → PROCESSING；PROCESSING → RESOLVED/IGNORED；RESOLVED → CLOSED；
 * IGNORED/CLOSED 为终态。
 */
public final class ExpenseFinanceConstants {

    private ExpenseFinanceConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_FINANCE_BATCH = "GAD_EXPENSE_FINANCE_BATCH";
    public static final String BIZ_FINANCE_BATCH_LINE = "GAD_EXPENSE_FINANCE_BATCH_LINE";
    public static final String BIZ_RECONCILIATION = "GAD_EXPENSE_RECONCILIATION";
    public static final String BIZ_EXCEPTION = "GAD_EXPENSE_EXCEPTION";
    public static final String BIZ_FILE = "GAD_EXPENSE_FILE";

    // ------------------------------------------------------------ 发号业务类型
    public static final String NUMBER_FINANCE_BATCH = "GAD_EXPENSE_FINANCE_BATCH";
    public static final String NUMBER_RECONCILIATION = "GAD_EXPENSE_RECONCILIATION";
    public static final String NUMBER_EXCEPTION = "GAD_EXPENSE_EXCEPTION";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_VALIDATE = "VALIDATE";
    public static final String ACTION_READY = "READY";
    public static final String ACTION_SEND = "SEND";
    public static final String ACTION_RETRY = "RETRY";
    public static final String ACTION_RESULT = "RESULT";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_REMOVE = "REMOVE";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_CLOSE = "CLOSE";
    public static final String ACTION_HANDLE = "HANDLE";
    public static final String ACTION_RESOLVE = "RESOLVE";
    public static final String ACTION_BIND = "BIND";
    public static final String ACTION_REBIND = "REBIND";
    public static final String ACTION_UNBIND = "UNBIND";

    // ------------------------------------------------------------ 财务交接批次状态
    public static final String BATCH_STATUS_CREATED = "CREATED";
    public static final String BATCH_STATUS_VALIDATING = "VALIDATING";
    public static final String BATCH_STATUS_READY = "READY";
    public static final String BATCH_STATUS_SENDING = "SENDING";
    public static final String BATCH_STATUS_SUCCESS = "SUCCESS";
    public static final String BATCH_STATUS_PARTIAL_FAILED = "PARTIAL_FAILED";
    public static final String BATCH_STATUS_FAILED = "FAILED";
    public static final String BATCH_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> BATCH_STATUSES = List.of(
            BATCH_STATUS_CREATED, BATCH_STATUS_VALIDATING, BATCH_STATUS_READY,
            BATCH_STATUS_SENDING, BATCH_STATUS_SUCCESS, BATCH_STATUS_PARTIAL_FAILED,
            BATCH_STATUS_FAILED, BATCH_STATUS_CANCELLED);
    public static final List<String> BATCH_MUTABLE_LINE_STATUSES = List.of(
            BATCH_STATUS_CREATED, BATCH_STATUS_VALIDATING, BATCH_STATUS_READY);
    public static final List<String> BATCH_SENDABLE_STATUSES = List.of(
            BATCH_STATUS_READY, BATCH_STATUS_FAILED, BATCH_STATUS_PARTIAL_FAILED);
    public static final List<String> BATCH_RESULT_STATUSES = List.of(
            BATCH_STATUS_SUCCESS, BATCH_STATUS_PARTIAL_FAILED, BATCH_STATUS_FAILED);

    private static final Map<String, Set<String>> BATCH_TRANSITIONS = Map.of(
            BATCH_STATUS_CREATED, Set.of(BATCH_STATUS_VALIDATING, BATCH_STATUS_CANCELLED),
            BATCH_STATUS_VALIDATING, Set.of(BATCH_STATUS_READY, BATCH_STATUS_CANCELLED),
            BATCH_STATUS_READY, Set.of(BATCH_STATUS_SENDING, BATCH_STATUS_CANCELLED),
            BATCH_STATUS_SENDING, Set.of(BATCH_STATUS_SUCCESS, BATCH_STATUS_PARTIAL_FAILED,
                    BATCH_STATUS_FAILED),
            BATCH_STATUS_FAILED, Set.of(BATCH_STATUS_SENDING),
            BATCH_STATUS_PARTIAL_FAILED, Set.of(BATCH_STATUS_SENDING),
            BATCH_STATUS_SUCCESS, Set.of(),
            BATCH_STATUS_CANCELLED, Set.of());

    public static boolean canBatchTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = BATCH_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    /** 可维护明细（新增/移除）与允许取消的批次状态：CREATED/VALIDATING/READY。 */
    public static boolean isBatchLineMutable(String status) {
        return BATCH_MUTABLE_LINE_STATUSES.contains(status);
    }

    public static boolean isBatchTerminal(String status) {
        return BATCH_STATUS_SUCCESS.equals(status) || BATCH_STATUS_CANCELLED.equals(status);
    }

    // ------------------------------------------------------------ 财务交接明细状态
    public static final String LINE_STATUS_PENDING = "PENDING";
    public static final String LINE_STATUS_SUCCESS = "SUCCESS";
    public static final String LINE_STATUS_FAILED = "FAILED";
    public static final String LINE_STATUS_REJECTED = "REJECTED";
    public static final List<String> LINE_STATUSES = List.of(
            LINE_STATUS_PENDING, LINE_STATUS_SUCCESS, LINE_STATUS_FAILED, LINE_STATUS_REJECTED);

    private static final Map<String, Set<String>> LINE_TRANSITIONS = Map.of(
            LINE_STATUS_PENDING, Set.of(LINE_STATUS_SUCCESS, LINE_STATUS_FAILED, LINE_STATUS_REJECTED),
            LINE_STATUS_FAILED, Set.of(LINE_STATUS_PENDING, LINE_STATUS_SUCCESS, LINE_STATUS_REJECTED),
            LINE_STATUS_SUCCESS, Set.of(),
            LINE_STATUS_REJECTED, Set.of());

    public static boolean canLineTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = LINE_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isLineTerminal(String status) {
        return LINE_STATUS_SUCCESS.equals(status) || LINE_STATUS_REJECTED.equals(status);
    }

    // ------------------------------------------------------------ 财务对账
    public static final String RECON_TYPE_BATCH = "BATCH";
    public static final String RECON_TYPE_EXPENSE = "EXPENSE";
    public static final String RECON_TYPE_PERIOD = "PERIOD";
    public static final List<String> RECON_TYPES = List.of(
            RECON_TYPE_BATCH, RECON_TYPE_EXPENSE, RECON_TYPE_PERIOD);

    public static final String RECON_RESULT_MATCHED = "MATCHED";
    public static final String RECON_RESULT_DIFFERENT = "DIFFERENT";
    public static final String RECON_RESULT_MISSING = "MISSING";
    public static final String RECON_RESULT_ERROR = "ERROR";
    public static final List<String> RECON_RESULTS = List.of(
            RECON_RESULT_MATCHED, RECON_RESULT_DIFFERENT, RECON_RESULT_MISSING, RECON_RESULT_ERROR);

    public static final String RECON_STATUS_OPEN = "OPEN";
    public static final String RECON_STATUS_CONFIRMED = "CONFIRMED";
    public static final String RECON_STATUS_CLOSED = "CLOSED";
    public static final List<String> RECON_STATUSES = List.of(
            RECON_STATUS_OPEN, RECON_STATUS_CONFIRMED, RECON_STATUS_CLOSED);

    private static final Map<String, Set<String>> RECON_TRANSITIONS = Map.of(
            RECON_STATUS_OPEN, Set.of(RECON_STATUS_CONFIRMED, RECON_STATUS_CLOSED),
            RECON_STATUS_CONFIRMED, Set.of(RECON_STATUS_CLOSED),
            RECON_STATUS_CLOSED, Set.of());

    public static boolean canReconTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = RECON_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 异常记录
    public static final String EXCEPTION_TYPE_DUPLICATE = "DUPLICATE";
    public static final String EXCEPTION_TYPE_BUDGET = "BUDGET";
    public static final String EXCEPTION_TYPE_INVOICE = "INVOICE";
    public static final String EXCEPTION_TYPE_FINANCE = "FINANCE";
    public static final String EXCEPTION_TYPE_ALLOCATION = "ALLOCATION";
    public static final String EXCEPTION_TYPE_DATA = "DATA";
    public static final String EXCEPTION_TYPE_OTHER = "OTHER";
    public static final List<String> EXCEPTION_TYPES = List.of(
            EXCEPTION_TYPE_DUPLICATE, EXCEPTION_TYPE_BUDGET, EXCEPTION_TYPE_INVOICE,
            EXCEPTION_TYPE_FINANCE, EXCEPTION_TYPE_ALLOCATION, EXCEPTION_TYPE_DATA,
            EXCEPTION_TYPE_OTHER);

    public static final String SEVERITY_LOW = "LOW";
    public static final String SEVERITY_NORMAL = "NORMAL";
    public static final String SEVERITY_HIGH = "HIGH";
    public static final String SEVERITY_CRITICAL = "CRITICAL";
    public static final List<String> SEVERITIES = List.of(
            SEVERITY_LOW, SEVERITY_NORMAL, SEVERITY_HIGH, SEVERITY_CRITICAL);

    public static final String BUSINESS_TYPE_EXPENSE = "EXPENSE";
    public static final String BUSINESS_TYPE_BUDGET = "BUDGET";
    public static final String BUSINESS_TYPE_ALLOCATION = "ALLOCATION";
    public static final String BUSINESS_TYPE_FINANCE = "FINANCE";
    public static final String BUSINESS_TYPE_OTHER = "OTHER";
    public static final List<String> EXCEPTION_BUSINESS_TYPES = List.of(
            BUSINESS_TYPE_EXPENSE, BUSINESS_TYPE_BUDGET, BUSINESS_TYPE_ALLOCATION,
            BUSINESS_TYPE_FINANCE, BUSINESS_TYPE_OTHER);

    public static final String EXCEPTION_STATUS_OPEN = "OPEN";
    public static final String EXCEPTION_STATUS_PROCESSING = "PROCESSING";
    public static final String EXCEPTION_STATUS_RESOLVED = "RESOLVED";
    public static final String EXCEPTION_STATUS_IGNORED = "IGNORED";
    public static final String EXCEPTION_STATUS_CLOSED = "CLOSED";
    public static final List<String> EXCEPTION_STATUSES = List.of(
            EXCEPTION_STATUS_OPEN, EXCEPTION_STATUS_PROCESSING, EXCEPTION_STATUS_RESOLVED,
            EXCEPTION_STATUS_IGNORED, EXCEPTION_STATUS_CLOSED);
    public static final List<String> EXCEPTION_RESOLVE_TARGETS = List.of(
            EXCEPTION_STATUS_RESOLVED, EXCEPTION_STATUS_IGNORED);

    private static final Map<String, Set<String>> EXCEPTION_TRANSITIONS = Map.of(
            EXCEPTION_STATUS_OPEN, Set.of(EXCEPTION_STATUS_PROCESSING),
            EXCEPTION_STATUS_PROCESSING, Set.of(EXCEPTION_STATUS_RESOLVED, EXCEPTION_STATUS_IGNORED),
            EXCEPTION_STATUS_RESOLVED, Set.of(EXCEPTION_STATUS_CLOSED),
            EXCEPTION_STATUS_IGNORED, Set.of(),
            EXCEPTION_STATUS_CLOSED, Set.of());

    public static boolean canExceptionTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = EXCEPTION_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isExceptionTerminal(String status) {
        return EXCEPTION_STATUS_CLOSED.equals(status) || EXCEPTION_STATUS_IGNORED.equals(status);
    }

    // ------------------------------------------------------------ 费用附件关联
    public static final String FILE_CATEGORY_INVOICE = "INVOICE";
    public static final String FILE_CATEGORY_RECEIPT = "RECEIPT";
    public static final String FILE_CATEGORY_CONTRACT = "CONTRACT";
    public static final String FILE_CATEGORY_PROOF = "PROOF";
    public static final String FILE_CATEGORY_OTHER = "OTHER";
    public static final List<String> FILE_CATEGORIES = List.of(
            FILE_CATEGORY_INVOICE, FILE_CATEGORY_RECEIPT, FILE_CATEGORY_CONTRACT,
            FILE_CATEGORY_PROOF, FILE_CATEGORY_OTHER);

    public static final String FILE_STATUS_ACTIVE = "ACTIVE";
    public static final String FILE_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> FILE_STATUSES = List.of(
            FILE_STATUS_ACTIVE, FILE_STATUS_INACTIVE);

    // ------------------------------------------------------------ 长度与边界
    public static final int BATCH_NO_MAX_LEN = 64;
    public static final int ACCOUNTING_PERIOD_MAX_LEN = 16;
    public static final int EXTERNAL_BATCH_ID_MAX_LEN = 128;
    public static final int EXTERNAL_DOCUMENT_NO_MAX_LEN = 128;
    public static final int ERROR_CODE_MAX_LEN = 64;
    public static final int ERROR_MESSAGE_MAX_LEN = 2000;
    public static final int EXTERNAL_RESULT_MAX_LEN = 8000;
    public static final int EXPENSE_NO_SNAPSHOT_MAX_LEN = 64;
    public static final int RECONCILIATION_NO_MAX_LEN = 64;
    public static final int DIFFERENCE_REASON_MAX_LEN = 2000;
    public static final int EXCEPTION_NO_MAX_LEN = 64;
    public static final int EXCEPTION_DESCRIPTION_MAX_LEN = 2000;
    public static final int RESOLUTION_MAX_LEN = 2000;
    public static final int CURRENCY_LENGTH = 3;
    public static final int AMOUNT_MAX_SCALE = 6;
    public static final int REASON_MAX_LEN = 500;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int EXTERNAL_BATCH_ID_PREFIX_LEN = 128;
    public static final String EXTERNAL_BATCH_ID_PREFIX = "FIN-";
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_BATCH_CREATE_REASON = "创建财务交接批次";
    public static final String DEFAULT_BATCH_UPDATE_REASON = "修改财务交接批次";
    public static final String DEFAULT_BATCH_VALIDATE_REASON = "校验财务交接批次";
    public static final String DEFAULT_BATCH_SEND_REASON = "发送财务交接批次";
    public static final String DEFAULT_BATCH_RESULT_REASON = "回写财务交接批次结果";
    public static final String DEFAULT_BATCH_CANCEL_REASON = "取消财务交接批次";
    public static final String DEFAULT_LINE_ADD_REASON = "新增财务交接明细";
    public static final String DEFAULT_LINE_REMOVE_REASON = "移除财务交接明细";
    public static final String DEFAULT_LINE_RESULT_REASON = "回写财务交接明细结果";
    public static final String DEFAULT_RECON_CREATE_REASON = "创建财务对账记录";
    public static final String DEFAULT_RECON_CONFIRM_REASON = "确认财务对账记录";
    public static final String DEFAULT_RECON_CLOSE_REASON = "关闭财务对账记录";
    public static final String DEFAULT_EXCEPTION_CREATE_REASON = "创建行政费用异常记录";
    public static final String DEFAULT_EXCEPTION_HANDLE_REASON = "开始处理行政费用异常记录";
    public static final String DEFAULT_EXCEPTION_RESOLVE_REASON = "处理行政费用异常记录";
    public static final String DEFAULT_EXCEPTION_CLOSE_REASON = "关闭行政费用异常记录";
    public static final String DEFAULT_FILE_BIND_REASON = "绑定费用附件关联";
    public static final String DEFAULT_FILE_REBIND_REASON = "重新绑定费用附件关联";
    public static final String DEFAULT_FILE_UNBIND_REASON = "解绑费用附件关联";

    // ------------------------------------------------------------ 批次结果回写固定错误说明
    public static final String BATCH_FAILED_MESSAGE = "批次明细全部处理失败";
    public static final String BATCH_PARTIAL_FAILED_MESSAGE = "批次明细部分处理失败";
}
