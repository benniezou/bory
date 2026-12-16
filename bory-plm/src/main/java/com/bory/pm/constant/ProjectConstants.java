package com.bory.pm.constant;

/**
 * 项目管理 V1.0 常量（状态机 / 角色 / 动作 / 编号业务类型）。
 * <p>
 * 值域与字典 erp_pm_* 一致（建表脚本 sql/pm/01_pm_v1_ddl.sql，字典种子
 * sql/pm/02_pm_v1_dict_seed.sql，共 50 类 erp_pm_* 字典）；后端只认这里的常量，
 * 前端展示文案走字典，二者不得各写一套字面量。
 *
 * @author bory
 * @date 2026-12-08
 */
public final class ProjectConstants
{
    private ProjectConstants()
    {
    }

    /** 单公司部署的默认公司ID（pm_project.company_id） */
    public static final long DEFAULT_COMPANY_ID = 1L;

    /* ---------------- 项目状态 ---------------- */
    public static final String PROJECT_DRAFT = "DRAFT";
    public static final String PROJECT_ACTIVE = "ACTIVE";
    public static final String PROJECT_ON_HOLD = "ON_HOLD";
    public static final String PROJECT_CLOSED = "CLOSED";
    public static final String PROJECT_CANCELLED = "CANCELLED";

    /* ---------------- 结项状态 ---------------- */
    public static final String CLOSURE_NOT_STARTED = "NOT_STARTED";
    public static final String CLOSURE_CHECKING = "CHECKING";
    public static final String CLOSURE_READY = "READY";
    public static final String CLOSURE_CLOSED = "CLOSED";
    public static final String CLOSURE_REJECTED = "REJECTED";

    /* ---------------- 任务状态 ---------------- */
    public static final String TASK_TODO = "TODO";
    public static final String TASK_IN_PROGRESS = "IN_PROGRESS";
    public static final String TASK_BLOCKED = "BLOCKED";
    public static final String TASK_COMPLETED = "COMPLETED";
    public static final String TASK_CANCELLED = "CANCELLED";

    /* ---------------- 任务成员 ---------------- */
    public static final String MEMBER_ROLE_RESPONSIBLE = "RESPONSIBLE";
    public static final String MEMBER_ROLE_COLLABORATOR = "COLLABORATOR";
    public static final String MEMBER_ACTIVE = "ACTIVE";
    public static final String MEMBER_COMPLETED = "COMPLETED";
    public static final String MEMBER_WITHDRAWN = "WITHDRAWN";

    /* ---------------- 工时 ---------------- */
    public static final String WORKLOG_DRAFT = "DRAFT";
    public static final String WORKLOG_CONFIRMED = "CONFIRMED";
    public static final String WORKLOG_VOID = "VOID";

    /* ---------------- 预算 ---------------- */
    public static final String BUDGET_DRAFT = "DRAFT";
    public static final String BUDGET_ACTIVE = "ACTIVE";
    public static final String BUDGET_FROZEN = "FROZEN";
    public static final String BUDGET_CLOSED = "CLOSED";

    /* ---------------- 预算用量比对（Q117 / BORY-12-0333） ---------------- */
    /** 用量正常：累计确认成本未达预警阈值 */
    public static final String BUDGET_USAGE_NORMAL = "NORMAL";
    /** 用量预警：累计确认成本达到阈值但未超预算（软提示，不拦截） */
    public static final String BUDGET_USAGE_WARN = "WARN";
    /** 用量超支：累计确认成本超出预算总额（结项硬拦截） */
    public static final String BUDGET_USAGE_OVER = "OVER";
    /** 无法比对：无生效预算或预算币种与项目本位币不一致（结项按硬拦截处理） */
    public static final String BUDGET_USAGE_UNKNOWN = "UNKNOWN";
    /** sys_config 参数键：结项/成本侧超支预警阈值（百分比，取值 1-100，未配置默认 90） */
    public static final String CONFIG_BUDGET_WARN_RATIO = "erp.pm.cost.budgetWarnRatio";
    /** 预警阈值缺省值（百分比） */
    public static final int DEFAULT_BUDGET_WARN_RATIO_PERCENT = 90;

    /* ---------------- 成本 ---------------- */
    public static final String COST_DRAFT = "DRAFT";
    public static final String COST_CONFIRMED = "CONFIRMED";
    public static final String COST_VOID = "VOID";

    /* ---------------- 问题 ---------------- */
    public static final String ISSUE_OPEN = "OPEN";
    public static final String ISSUE_IN_PROGRESS = "IN_PROGRESS";
    public static final String ISSUE_RESOLVED = "RESOLVED";
    public static final String ISSUE_CLOSED = "CLOSED";
    public static final String ISSUE_CANCELLED = "CANCELLED";
    /** 严重问题：结项硬性条件按此集合统计未关闭数量 */
    public static final java.util.Set<String> ISSUE_SEVERE = java.util.Set.of("HIGH", "CRITICAL");

    /* ---------------- 交付物 ---------------- */
    public static final String DELIVERY_PLANNED = "PLANNED";
    public static final String DELIVERY_IN_REVIEW = "IN_REVIEW";
    public static final String DELIVERY_ACCEPTED = "ACCEPTED";
    public static final String DELIVERY_DELIVERED = "DELIVERED";
    public static final String DELIVERY_REJECTED = "REJECTED";
    /** 严格结项认可的有效交付状态 */
    public static final java.util.Set<String> DELIVERY_VALID = java.util.Set.of("DELIVERED", "ACCEPTED");

    /* ---------------- 阶段 / 里程碑 / 评审 ---------------- */
    public static final String PHASE_NOT_STARTED = "NOT_STARTED";
    public static final String PHASE_IN_PROGRESS = "IN_PROGRESS";
    public static final String PHASE_COMPLETED = "COMPLETED";
    public static final String PHASE_CANCELLED = "CANCELLED";
    public static final String GATE_PASS = "PASS";
    public static final String GATE_CONDITIONAL_PASS = "CONDITIONAL_PASS";
    public static final String GATE_FAIL = "FAIL";

    /* ---------------- BOM 关联 ---------------- */
    public static final String BOM_RELATION_ACTIVE = "ACTIVE";

    /* ---------------- 文件 ---------------- */
    public static final String FILE_SCAN_PENDING = "PENDING";
    public static final String FILE_SCAN_CLEAN = "CLEAN";
    public static final String FILE_SCAN_INFECTED = "INFECTED";
    public static final String FILE_SCAN_ERROR = "ERROR";
    public static final String FILE_SCAN_SKIPPED = "SKIPPED";
    public static final String FILE_AVAILABLE = "AVAILABLE";

    /* ---------------- 状态履历动作 ---------------- */
    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_UPDATE = "UPDATE";
    public static final String ACTION_SUBMIT = "SUBMIT";
    public static final String ACTION_START = "START";
    public static final String ACTION_PAUSE = "PAUSE";
    public static final String ACTION_RESUME = "RESUME";
    public static final String ACTION_CLOSE = "CLOSE";
    public static final String ACTION_REOPEN = "REOPEN";
    public static final String ACTION_CANCEL = "CANCEL";

    /* ---------------- 任务履历动作 ---------------- */
    public static final String TASK_LOG_CREATE = "CREATE";
    public static final String TASK_LOG_START = "START";
    public static final String TASK_LOG_PROGRESS = "PROGRESS";
    public static final String TASK_LOG_BLOCK = "BLOCK";
    public static final String TASK_LOG_RESUME = "RESUME";
    public static final String TASK_LOG_COMPLETE = "COMPLETE";
    public static final String TASK_LOG_REOPEN = "REOPEN";
    public static final String TASK_LOG_ASSIGN = "ASSIGN";
    public static final String TASK_LOG_EDIT = "EDIT";

    /* ---------------- 编号业务类型（sys_number_rule.business_type） ---------------- */
    /** 项目编号复用既有规则 PROJECT（PRJ-yyyyMM-00001） */
    public static final String NUMBER_PROJECT = "PROJECT";
    public static final String NUMBER_TASK = "PM_TASK";
    public static final String NUMBER_BUDGET = "PM_BUDGET";
    public static final String NUMBER_BUDGET_CHANGE = "PM_BUDGET_CHANGE";
    public static final String NUMBER_COST = "PM_COST";
    public static final String NUMBER_CHANGE = "PM_CHANGE";
    public static final String NUMBER_DELIVERABLE = "PM_DELIVERABLE";
    public static final String NUMBER_ISSUE = "PM_ISSUE";
    public static final String NUMBER_MILESTONE = "PM_MILESTONE";
    public static final String NUMBER_PHASE = "PM_PHASE";
    public static final String NUMBER_PROTOTYPE = "PM_PROTOTYPE";
    public static final String NUMBER_REQUIREMENT = "PM_REQUIREMENT";
    public static final String NUMBER_CLOSURE = "PM_CLOSURE";
    public static final String NUMBER_REVIEW = "PM_REVIEW";
}
