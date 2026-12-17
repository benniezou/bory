package com.bory.gad.expense.allocation.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-10 批次8B 费用分摊域常量与状态机。
 *
 * <p>分摊规则（gad_expense_allocation_rule）：(company_id, rule_code, rule_version) 唯一；
 * 状态 DRAFT → ACTIVE / INACTIVE，ACTIVE ↔ INACTIVE；仅 DRAFT 可编辑，ACTIVE/INACTIVE 可升级新版本（新版本 DRAFT）。
 *
 * <p>分摊单（gad_expense_allocation）：allocation_no 由 GAD_EXPENSE_ALLOCATION 发号（前缀 GAD-EAL）；
 * 状态 DRAFT → CONFIRMED，DRAFT/CONFIRMED → CANCELLED；仅 DRAFT 可编辑，CANCELLED 为终态；
 * 确认要求至少 1 条明细且明细分摊金额合计 6 位精度精确等于 total_amount；确认人不得为创建人。
 *
 * <p>分摊明细（gad_expense_allocation_line）：仅所属分摊单 DRAFT 时可新增/修改/删除/整体替换；
 * 草稿阶段明细合计不得超过分摊单总额，确认时必须相等。
 *
 * <p>金额尾差处理：按规则试算/生成时采用「尾差归最后一行」策略——前 n-1 行按 HALF_UP 保留 6 位小数，
 * 最后一行 = 总额 - 前 n-1 行合计，保证合计精确等于总额；比例合计校验为 8 位小数精确等于 1。
 */
public final class ExpenseAllocationConstants {

    private ExpenseAllocationConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_ALLOCATION_RULE = "GAD_EXPENSE_ALLOCATION_RULE";
    public static final String BIZ_ALLOCATION = "GAD_EXPENSE_ALLOCATION";
    public static final String BIZ_ALLOCATION_LINE = "GAD_EXPENSE_ALLOCATION_LINE";

    // ------------------------------------------------------------ 发号业务类型
    public static final String NUMBER_ALLOCATION = "GAD_EXPENSE_ALLOCATION";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS_CHANGE = "STATUS_CHANGE";
    public static final String ACTION_NEW_VERSION = "NEW_VERSION";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_RECALC = "RECALC";
    public static final String ACTION_ADD = "ADD";
    public static final String ACTION_DELETE = "DELETE";
    public static final String ACTION_REPLACE = "REPLACE";

    // ------------------------------------------------------------ 规则类型
    public static final String RULE_TYPE_FIXED_RATIO = "FIXED_RATIO";
    public static final String RULE_TYPE_EQUAL = "EQUAL";
    public static final String RULE_TYPE_QUANTITY = "QUANTITY";
    public static final String RULE_TYPE_HEADCOUNT = "HEADCOUNT";
    public static final String RULE_TYPE_CUSTOM = "CUSTOM";
    public static final List<String> RULE_TYPES = List.of(
            RULE_TYPE_FIXED_RATIO, RULE_TYPE_EQUAL, RULE_TYPE_QUANTITY,
            RULE_TYPE_HEADCOUNT, RULE_TYPE_CUSTOM);

    // ------------------------------------------------------------ 规则状态
    public static final String RULE_STATUS_DRAFT = "DRAFT";
    public static final String RULE_STATUS_ACTIVE = "ACTIVE";
    public static final String RULE_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> RULE_STATUSES = List.of(
            RULE_STATUS_DRAFT, RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE);
    private static final Map<String, Set<String>> RULE_TRANSITIONS = Map.of(
            RULE_STATUS_DRAFT, Set.of(RULE_STATUS_ACTIVE, RULE_STATUS_INACTIVE),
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

    /** 可升级新版本的规则状态：已生效（ACTIVE）或已停用（INACTIVE）。 */
    public static boolean canNewRuleVersion(String status) {
        return RULE_STATUS_ACTIVE.equals(status) || RULE_STATUS_INACTIVE.equals(status);
    }

    // ------------------------------------------------------------ 分摊单状态
    public static final String ALLOCATION_STATUS_DRAFT = "DRAFT";
    public static final String ALLOCATION_STATUS_CONFIRMED = "CONFIRMED";
    public static final String ALLOCATION_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> ALLOCATION_STATUSES = List.of(
            ALLOCATION_STATUS_DRAFT, ALLOCATION_STATUS_CONFIRMED, ALLOCATION_STATUS_CANCELLED);
    private static final Map<String, Set<String>> ALLOCATION_TRANSITIONS = Map.of(
            ALLOCATION_STATUS_DRAFT, Set.of(ALLOCATION_STATUS_CONFIRMED, ALLOCATION_STATUS_CANCELLED),
            ALLOCATION_STATUS_CONFIRMED, Set.of(ALLOCATION_STATUS_CANCELLED));

    public static boolean canAllocationTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = ALLOCATION_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isAllocationEditable(String status) {
        return ALLOCATION_STATUS_DRAFT.equals(status);
    }

    /** 允许被分摊的来源费用单状态：已确认、已过账、已关闭。 */
    public static boolean isSourceExpenseAllocatable(String expenseStatus) {
        return "CONFIRMED".equals(expenseStatus)
                || "POSTED".equals(expenseStatus)
                || "CLOSED".equals(expenseStatus);
    }

    // ------------------------------------------------------------ 长度与边界
    public static final int RULE_CODE_MAX_LEN = 64;
    public static final int RULE_NAME_MAX_LEN = 128;
    public static final int SOURCE_DOMAIN_MAX_LEN = 32;
    public static final int ALLOCATION_BASIS_MAX_LEN = 32;
    public static final int RULE_CONFIG_MAX_LEN = 4000;
    public static final int ALLOCATION_NO_MAX_LEN = 64;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int LINE_REMARK_MAX_LEN = 1000;
    public static final int COST_CENTER_MAX_LEN = 64;
    public static final int PROJECT_CODE_MAX_LEN = 64;
    public static final int CURRENCY_LENGTH = 3;
    public static final int AMOUNT_MAX_SCALE = 6;
    public static final int RATIO_MAX_SCALE = 8;
    public static final int REASON_MAX_LEN = 500;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int DEFAULT_RULE_VERSION = 1;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_RULE_CREATE_REASON = "创建费用分摊规则";
    public static final String DEFAULT_RULE_UPDATE_REASON = "修改费用分摊规则";
    public static final String DEFAULT_RULE_STATUS_REASON = "变更费用分摊规则状态";
    public static final String DEFAULT_RULE_VERSION_REASON = "升级费用分摊规则版本";
    public static final String DEFAULT_ALLOCATION_CREATE_REASON = "创建费用分摊单";
    public static final String DEFAULT_ALLOCATION_UPDATE_REASON = "修改费用分摊单";
    public static final String DEFAULT_ALLOCATION_CONFIRM_REASON = "确认费用分摊单";
    public static final String DEFAULT_ALLOCATION_CANCEL_REASON = "取消费用分摊单";
    public static final String DEFAULT_ALLOCATION_RECALC_REASON = "重算费用分摊单金额";
    public static final String DEFAULT_LINE_ADD_REASON = "新增费用分摊明细";
    public static final String DEFAULT_LINE_UPDATE_REASON = "修改费用分摊明细";
    public static final String DEFAULT_LINE_DELETE_REASON = "删除费用分摊明细";
    public static final String DEFAULT_LINE_REPLACE_REASON = "整体替换费用分摊明细";
}
