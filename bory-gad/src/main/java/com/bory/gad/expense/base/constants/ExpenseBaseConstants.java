package com.bory.gad.expense.base.constants;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GAD-10 批次8A 行政费用基础域常量：费用分类、费用政策、预算期间。
 *
 * <p>费用分类状态：ACTIVE ↔ INACTIVE（停用不物理删除，被引用时禁止修改）。
 * 费用政策状态：DRAFT → ACTIVE ↔ INACTIVE；仅 DRAFT 可编辑，生效后可升版本（新版本初始 DRAFT）。
 * 预算期间状态：OPEN → CLOSED（关闭后不可编辑/删除，不允许物理删除）。
 */
public final class ExpenseBaseConstants {

    private ExpenseBaseConstants() {
    }

    // ------------------------------------------------------------ 业务类型（gad_status_log.business_type / 幂等业务类型）
    public static final String BIZ_CATEGORY = "GAD_EXPENSE_CATEGORY";
    public static final String BIZ_POLICY = "GAD_EXPENSE_POLICY";
    public static final String BIZ_BUDGET_PERIOD = "GAD_EXPENSE_BUDGET_PERIOD";

    // ------------------------------------------------------------ 动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS_CHANGE = "STATUS_CHANGE";
    public static final String ACTION_NEW_VERSION = "NEW_VERSION";

    // ------------------------------------------------------------ 费用性质
    public static final String NATURE_OPERATING = "OPERATING";
    public static final String NATURE_CAPITAL = "CAPITAL";
    public static final String NATURE_OTHER = "OTHER";
    public static final List<String> EXPENSE_NATURES = List.of(
            NATURE_OPERATING, NATURE_CAPITAL, NATURE_OTHER);

    // ------------------------------------------------------------ 分类状态
    public static final String CATEGORY_STATUS_ACTIVE = "ACTIVE";
    public static final String CATEGORY_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> CATEGORY_STATUSES = List.of(
            CATEGORY_STATUS_ACTIVE, CATEGORY_STATUS_INACTIVE);
    private static final Map<String, Set<String>> CATEGORY_TRANSITIONS = Map.of(
            CATEGORY_STATUS_ACTIVE, Set.of(CATEGORY_STATUS_INACTIVE),
            CATEGORY_STATUS_INACTIVE, Set.of(CATEGORY_STATUS_ACTIVE));

    public static boolean canCategoryTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = CATEGORY_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    // ------------------------------------------------------------ 政策状态
    public static final String POLICY_STATUS_DRAFT = "DRAFT";
    public static final String POLICY_STATUS_ACTIVE = "ACTIVE";
    public static final String POLICY_STATUS_INACTIVE = "INACTIVE";
    public static final List<String> POLICY_STATUSES = List.of(
            POLICY_STATUS_DRAFT, POLICY_STATUS_ACTIVE, POLICY_STATUS_INACTIVE);
    private static final Map<String, Set<String>> POLICY_TRANSITIONS = Map.of(
            POLICY_STATUS_DRAFT, Set.of(POLICY_STATUS_ACTIVE),
            POLICY_STATUS_ACTIVE, Set.of(POLICY_STATUS_INACTIVE),
            POLICY_STATUS_INACTIVE, Set.of(POLICY_STATUS_ACTIVE));

    public static boolean canPolicyTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = POLICY_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isPolicyEditable(String status) {
        return POLICY_STATUS_DRAFT.equals(status);
    }

    /** 可升级版本的状态：已生效（ACTIVE）或曾生效后停用（INACTIVE）。 */
    public static boolean canNewPolicyVersion(String status) {
        return POLICY_STATUS_ACTIVE.equals(status) || POLICY_STATUS_INACTIVE.equals(status);
    }

    // ------------------------------------------------------------ 预算期间状态
    public static final String PERIOD_STATUS_OPEN = "OPEN";
    public static final String PERIOD_STATUS_CLOSED = "CLOSED";
    public static final List<String> PERIOD_STATUSES = List.of(
            PERIOD_STATUS_OPEN, PERIOD_STATUS_CLOSED);
    private static final Map<String, Set<String>> PERIOD_TRANSITIONS = Map.of(
            PERIOD_STATUS_OPEN, Set.of(PERIOD_STATUS_CLOSED));

    public static boolean canPeriodTransit(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        Set<String> targets = PERIOD_TRANSITIONS.get(from);
        return targets != null && targets.contains(to);
    }

    public static boolean isPeriodEditable(String status) {
        return PERIOD_STATUS_OPEN.equals(status);
    }

    // ------------------------------------------------------------ 预算期间类型
    public static final String PERIOD_TYPE_MONTH = "MONTH";
    public static final String PERIOD_TYPE_QUARTER = "QUARTER";
    public static final String PERIOD_TYPE_YEAR = "YEAR";
    public static final List<String> PERIOD_TYPES = List.of(
            PERIOD_TYPE_MONTH, PERIOD_TYPE_QUARTER, PERIOD_TYPE_YEAR);

    // ------------------------------------------------------------ 长度与边界
    public static final int CATEGORY_CODE_MAX_LEN = 64;
    public static final int CATEGORY_NAME_MAX_LEN = 128;
    public static final int CATEGORY_PATH_MAX_LEN = 1000;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int POLICY_CODE_MAX_LEN = 64;
    public static final int POLICY_NAME_MAX_LEN = 128;
    public static final int SOURCE_DOMAIN_MAX_LEN = 32;
    public static final int POLICY_DESCRIPTION_MAX_LEN = 2000;
    public static final int PERIOD_CODE_MAX_LEN = 32;
    public static final int PERIOD_NAME_MAX_LEN = 128;
    public static final int CURRENCY_LENGTH = 3;
    public static final int MAX_CATEGORY_DEPTH = 20;
    public static final int AMOUNT_MAX_SCALE = 6;
    public static final int TAX_RATE_MAX_SCALE = 4;
    public static final int REASON_MAX_LEN = 500;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final int DEFAULT_POLICY_VERSION = 1;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认变更原因
    public static final String DEFAULT_CATEGORY_CREATE_REASON = "创建行政费用分类";
    public static final String DEFAULT_CATEGORY_UPDATE_REASON = "修改行政费用分类";
    public static final String DEFAULT_CATEGORY_STATUS_REASON = "变更行政费用分类状态";
    public static final String DEFAULT_POLICY_CREATE_REASON = "创建行政费用政策";
    public static final String DEFAULT_POLICY_UPDATE_REASON = "修改行政费用政策";
    public static final String DEFAULT_POLICY_STATUS_REASON = "变更行政费用政策状态";
    public static final String DEFAULT_POLICY_VERSION_REASON = "升级行政费用政策版本";
    public static final String DEFAULT_PERIOD_CREATE_REASON = "创建行政费用预算期间";
    public static final String DEFAULT_PERIOD_UPDATE_REASON = "修改行政费用预算期间";
    public static final String DEFAULT_PERIOD_STATUS_REASON = "变更行政费用预算期间状态";
}
