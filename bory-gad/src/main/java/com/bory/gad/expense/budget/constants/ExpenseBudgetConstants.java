package com.bory.gad.expense.budget.constants;

import java.util.List;

/**
 * GAD-10 批次8B 行政费用预算域常量：预算、预算调整、预算流水。
 *
 * <p>一、预算余额口径（三张预算表 + 流水统一公式）：
 * <pre>
 *   available_amount = budget_amount + adjusted_amount - consumed_amount
 * </pre>
 * actual_amount 为统计口径（实际发生金额），仅累计展示，不参与可用金额扣减，避免与 consumed 重复扣减。
 *
 * <p>二、预算流水类型对预算余额的影响（{@link #TRANSACTION_TYPES}）：
 * <ul>
 *   <li>RESERVE 占用：consumed_amount += amount，available 重算；BLOCK 模式下 available &lt; 0 拒绝，
 *       WARNING 模式允许并在流水备注/审计中标记超支预警，NONE 模式允许；</li>
 *   <li>RELEASE 释放：consumed_amount -= amount（不得低于 0），available 重算；</li>
 *   <li>ACTUAL 实际发生：actual_amount += amount（统计口径，不改 consumed/available），仅允许 ACTIVE/FROZEN 预算；</li>
 *   <li>ADJUSTMENT 流水调整：adjusted_amount += amount，available 重算；BLOCK 模式下 available &lt; 0 拒绝；
 *       （与预算调整单独立的预算内直接调增流水入口，预算调整单走调整单确认流程）；</li>
 *   <li>REVERSAL 冲销占用：consumed_amount -= amount（不得低于 0），available 重算，用于冲销已登记占用。</li>
 * </ul>
 *
 * <p>三、预算调整单类型对预算余额的影响（{@link #ADJUSTMENT_TYPES}）：
 * INCREASE 调增预算 adjusted += amount；DECREASE 调减预算 adjusted -= amount 且要求新 available &gt;= 0；
 * TRANSFER 调出预算 adjusted -= amount、调入预算 adjusted += amount（要求调出后 available &gt;= 0），两张预算同一事务原子更新。
 */
public final class ExpenseBudgetConstants {

    // ------------------------------------------------------------ 业务类型（状态审计/幂等）
    public static final String BIZ_BUDGET = "GAD_EXPENSE_BUDGET";
    public static final String BIZ_BUDGET_ADJUSTMENT = "GAD_EXPENSE_BUDGET_ADJUSTMENT";
    public static final String BIZ_BUDGET_TRANSACTION = "GAD_EXPENSE_BUDGET_TRANSACTION";

    // ------------------------------------------------------------ 号码生成规则编码
    public static final String NUMBER_BUDGET = "GAD_EXPENSE_BUDGET";
    public static final String NUMBER_ADJUSTMENT = "GAD_EXPENSE_BUDGET_ADJUSTMENT";
    public static final String NUMBER_TRANSACTION = "GAD_EXPENSE_BUDGET_TRANSACTION";

    // ------------------------------------------------------------ 审计动作码
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_STATUS_CHANGE = "STATUS_CHANGE";
    public static final String ACTION_RECALC = "RECALC";
    public static final String ACTION_CONFIRM = "CONFIRM";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_ADJUSTMENT_APPLY = "ADJUSTMENT_APPLY";
    public static final String ACTION_BALANCE_CHANGE = "BALANCE_CHANGE";

    // ------------------------------------------------------------ 预算
    public static final String BUDGET_STATUS_DRAFT = "DRAFT";
    public static final String BUDGET_STATUS_ACTIVE = "ACTIVE";
    public static final String BUDGET_STATUS_FROZEN = "FROZEN";
    public static final String BUDGET_STATUS_CLOSED = "CLOSED";
    public static final List<String> BUDGET_STATUSES = List.of(BUDGET_STATUS_DRAFT,
            BUDGET_STATUS_ACTIVE, BUDGET_STATUS_FROZEN, BUDGET_STATUS_CLOSED);

    public static final String CONTROL_MODE_NONE = "NONE";
    public static final String CONTROL_MODE_WARNING = "WARNING";
    public static final String CONTROL_MODE_BLOCK = "BLOCK";
    public static final String CONTROL_MODE_DEFAULT = CONTROL_MODE_WARNING;
    public static final List<String> CONTROL_MODES = List.of(CONTROL_MODE_NONE,
            CONTROL_MODE_WARNING, CONTROL_MODE_BLOCK);

    /** 预算期间状态（8A 预算期间）：仅 OPEN 可挂接新预算/修改预算。 */
    public static final String PERIOD_STATUS_OPEN = "OPEN";

    // ------------------------------------------------------------ 预算调整
    public static final String ADJUSTMENT_TYPE_INCREASE = "INCREASE";
    public static final String ADJUSTMENT_TYPE_DECREASE = "DECREASE";
    public static final String ADJUSTMENT_TYPE_TRANSFER = "TRANSFER";
    public static final List<String> ADJUSTMENT_TYPES = List.of(ADJUSTMENT_TYPE_INCREASE,
            ADJUSTMENT_TYPE_DECREASE, ADJUSTMENT_TYPE_TRANSFER);

    public static final String ADJUSTMENT_STATUS_DRAFT = "DRAFT";
    public static final String ADJUSTMENT_STATUS_CONFIRMED = "CONFIRMED";
    public static final String ADJUSTMENT_STATUS_CANCELLED = "CANCELLED";
    public static final List<String> ADJUSTMENT_STATUSES = List.of(ADJUSTMENT_STATUS_DRAFT,
            ADJUSTMENT_STATUS_CONFIRMED, ADJUSTMENT_STATUS_CANCELLED);

    // ------------------------------------------------------------ 预算流水
    public static final String TRANSACTION_TYPE_RESERVE = "RESERVE";
    public static final String TRANSACTION_TYPE_RELEASE = "RELEASE";
    public static final String TRANSACTION_TYPE_ACTUAL = "ACTUAL";
    public static final String TRANSACTION_TYPE_ADJUSTMENT = "ADJUSTMENT";
    public static final String TRANSACTION_TYPE_REVERSAL = "REVERSAL";
    public static final List<String> TRANSACTION_TYPES = List.of(TRANSACTION_TYPE_RESERVE,
            TRANSACTION_TYPE_RELEASE, TRANSACTION_TYPE_ACTUAL, TRANSACTION_TYPE_ADJUSTMENT,
            TRANSACTION_TYPE_REVERSAL);

    // ------------------------------------------------------------ 字段长度
    public static final int BUDGET_NAME_MAX_LEN = 128;
    public static final int COST_CENTER_MAX_LEN = 64;
    public static final int REASON_MAX_LEN = 2000;
    public static final int REMARK_MAX_LEN = 1000;
    public static final int SOURCE_BUSINESS_TYPE_MAX_LEN = 48;
    public static final int IDEMPOTENCY_KEY_MAX_LEN = 128;
    public static final int CURRENCY_LEN = 3;
    public static final int AMOUNT_MAX_SCALE = 6;
    public static final int STATUS_LOG_REASON_MAX_LEN = 500;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 200L;

    // ------------------------------------------------------------ 默认审计原因
    public static final String DEFAULT_BUDGET_CREATE_REASON = "新建行政费用预算";
    public static final String DEFAULT_BUDGET_UPDATE_REASON = "修改行政费用预算";
    public static final String DEFAULT_BUDGET_STATUS_REASON = "行政费用预算状态变更";
    public static final String DEFAULT_BUDGET_RECALC_REASON = "重算预算可用金额";
    public static final String DEFAULT_ADJUSTMENT_CREATE_REASON = "新建预算调整单";
    public static final String DEFAULT_ADJUSTMENT_UPDATE_REASON = "修改预算调整单";
    public static final String DEFAULT_ADJUSTMENT_CONFIRM_REASON = "确认预算调整单";
    public static final String DEFAULT_ADJUSTMENT_CANCEL_REASON = "取消预算调整单";
    public static final String DEFAULT_TRANSACTION_CREATE_REASON = "登记预算流水";
    public static final String OVER_BUDGET_WARNING_PREFIX = "【预算超支预警】";

    private ExpenseBudgetConstants() {
    }

    /** 预算状态流转：DRAFT → ACTIVE/CLOSED；ACTIVE ↔ FROZEN；ACTIVE/FROZEN → CLOSED；CLOSED 终态。 */
    public static boolean canBudgetTransit(String from, String to) {
        if (from == null || to == null || from.equals(to)) {
            return false;
        }
        return switch (from) {
            case BUDGET_STATUS_DRAFT -> BUDGET_STATUS_ACTIVE.equals(to)
                    || BUDGET_STATUS_CLOSED.equals(to);
            case BUDGET_STATUS_ACTIVE -> BUDGET_STATUS_FROZEN.equals(to)
                    || BUDGET_STATUS_CLOSED.equals(to);
            case BUDGET_STATUS_FROZEN -> BUDGET_STATUS_ACTIVE.equals(to)
                    || BUDGET_STATUS_CLOSED.equals(to);
            default -> false;
        };
    }

    /** 仅 DRAFT 预算允许编辑预算要素（名称、期间、分类、部门、成本中心、币种、预算金额、控制模式）。 */
    public static boolean isBudgetEditable(String status) {
        return BUDGET_STATUS_DRAFT.equals(status);
    }

    /** 允许登记预算流水的预算状态：ACTIVE / FROZEN（DRAFT 未生效、CLOSED 已关账均拒绝）。 */
    public static boolean isTransactionAllowedStatus(String status) {
        return BUDGET_STATUS_ACTIVE.equals(status) || BUDGET_STATUS_FROZEN.equals(status);
    }

    /** 允许预算调整生效的预算状态：非 CLOSED（DRAFT/ACTIVE/FROZEN）。 */
    public static boolean isAdjustmentAllowedStatus(String status) {
        return status != null && !BUDGET_STATUS_CLOSED.equals(status);
    }

    /** 预算调整单状态流转：DRAFT → CONFIRMED/CANCELLED；CONFIRMED → CANCELLED；CANCELLED 终态。 */
    public static boolean canAdjustmentTransit(String from, String to) {
        if (from == null || to == null || from.equals(to)) {
            return false;
        }
        return switch (from) {
            case ADJUSTMENT_STATUS_DRAFT -> ADJUSTMENT_STATUS_CONFIRMED.equals(to)
                    || ADJUSTMENT_STATUS_CANCELLED.equals(to);
            case ADJUSTMENT_STATUS_CONFIRMED -> ADJUSTMENT_STATUS_CANCELLED.equals(to);
            default -> false;
        };
    }

    /** 仅 DRAFT 预算调整单允许编辑。 */
    public static boolean isAdjustmentEditable(String status) {
        return ADJUSTMENT_STATUS_DRAFT.equals(status);
    }
}
