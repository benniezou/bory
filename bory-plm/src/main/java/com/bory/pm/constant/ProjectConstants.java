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
    /** 经批准豁免（A03 PM-G56：并入 delivery_status，不新增第三状态字段；豁免必须留原因） */
    public static final String DELIVERY_WAIVED = "WAIVED";
    /** 已移交（HANDOVER 后版本行 frozen_flag=1，禁再提交新版，总体不变量二） */
    public static final String DELIVERY_HANDOVER = "HANDOVER";
    /** 严格结项认可的有效交付状态（WAIVED 视为满足但留痕；HANDOVER 为移交完成态） */
    public static final java.util.Set<String> DELIVERY_VALID =
            java.util.Set.of("DELIVERED", "ACCEPTED", "WAIVED", "HANDOVER");

    /* ---------------- 交付物来源二分（AUDIT-002 §5.1，字典 erp_pm_deliverable_source_type） ---------------- */
    /** PM 原生文件成果：存 file_id(DMS)+file_version_id+content_hash，authority_* 全空（校验②） */
    public static final String SOURCE_NATIVE = "NATIVE";
    /** 权威在专业模块：authority 三项齐且 file_id 空（校验③） */
    public static final String SOURCE_REFERENCE = "REFERENCE";

    /* ---------------- 交付物版本状态（pm_deliverable_version.submit_status，A03 六态，字典 erp_pm_deliverable_submit_status） ---------------- */
    public static final String VERSION_DRAFT = "DRAFT";
    public static final String VERSION_SUBMITTED = "SUBMITTED";
    public static final String VERSION_UNDER_REVIEW = "UNDER_REVIEW";
    public static final String VERSION_ACCEPTED = "ACCEPTED";
    public static final String VERSION_REJECTED = "REJECTED";
    public static final String VERSION_WITHDRAWN = "WITHDRAWN";
    /** SUPERSEDED（已被替代）为派生展示状态，不落库、不回写旧版本行（A03 PM-G53）——此常量仅用于口径注释与派生判断 */
    public static final java.util.Set<String> VERSION_STATUSES =
            java.util.Set.of("DRAFT", "SUBMITTED", "UNDER_REVIEW", "ACCEPTED", "REJECTED", "WITHDRAWN");
    /** 版本评审结论（review_result，对齐 SM06 PASS/FAIL 命名纪律的验收语义） */
    public static final String VERSION_REVIEW_ACCEPT = "ACCEPT";
    public static final String VERSION_REVIEW_REJECT = "REJECT";

    /* ---------------- 任务-SOP 绑定状态（pm_task_sop_binding.binding_status，PM-68A §91） ---------------- */
    public static final String BINDING_ACTIVE = "ACTIVE";
    public static final String BINDING_RELEASED = "RELEASED";
    /** 换版留痕态：ACTIVE→SUPERSEDED 必须走换版动作，不允许静默改 sop_version_id */
    public static final String BINDING_SUPERSEDED = "SUPERSEDED";

    /* ---------------- 任务-交付物关系（pm_task_deliverable.relation_type，A03 §8.1 四值） ---------------- */
    /** 任务生产/创建该交付物（进度归属：仅 primary 关系参与任务完成判定） */
    public static final String RELATION_PRODUCES = "PRODUCES";
    /** 任务对该交付物有贡献（不拥有），不计入任务完成的交付达成 */
    public static final String RELATION_CONTRIBUTES = "CONTRIBUTES";
    /** 任务消费/引用该交付物为输入（引用遵守版本准入矩阵与两种用途标记） */
    public static final String RELATION_USES = "USES";
    /** 任务对该交付物做验证；验收不重复计算（完成规则③） */
    public static final String RELATION_VERIFIES = "VERIFIES";
    public static final java.util.Set<String> TASK_DELIVERABLE_RELATIONS =
            java.util.Set.of("PRODUCES", "CONTRIBUTES", "USES", "VERIFIES");

    /* ---------------- 阶段门整改项类别（condition_items 结构化，pm-spec §5） ---------------- */
    /** 一般条件：非关键遗留事项，需明确责任人与期限方可放行 */
    public static final String GATE_CONDITION_GENERAL = "GENERAL";
    /** 安全/质量/技术强制条件与法规客户要求：未解除一律不放行（worst-wins） */
    public static final String GATE_CONDITION_MANDATORY = "MANDATORY";
    /** 专业否决：任何未解除条目不放行，不能用普通 CONDITIONAL_PASS 替代（PM-T13） */
    public static final String GATE_CONDITION_PROFESSIONAL_VETO = "PROFESSIONAL_VETO";
    /** CONDITIONAL_PASS 单独授权权限码（校验落地前的最小授权面） */
    public static final String PERMI_GATE_CONDITIONAL = "pm:gate:conditional";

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
