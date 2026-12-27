package com.bory.mes.production.service.esop;

/**
 * ESOP 域常量（值域对齐规格 §3.2 各枚举 + §8 五态四态；字典见
 * sql/migration/20261228_esop_v1_seed.sql）。
 *
 * @author bory
 * @date 2026-12-28
 */
public final class EsopConstants
{
    private EsopConstants()
    {
    }

    /** 匹配算法版本（§8.9：与规则快照是两个概念，回放与统计依赖它） */
    public static final String MATCH_RULE_VERSION = "ESOP_MATCH_V1";

    /** 快照结构版本（§8.7 三快照同构惯例） */
    public static final String SNAPSHOT_SCHEMA_VERSION = "ESOP_SNAPSHOT_V1";

    // ---------- 规则状态（mes_esop_rule_status） ----------
    public static final String RULE_DRAFT = "DRAFT";
    public static final String RULE_ACTIVE = "ACTIVE";
    public static final String RULE_INACTIVE = "INACTIVE";
    /** SOP 暂停/废止事件联动或缺失审核载体的留痕态（§11 采用值，见 EsopApplicabilityServiceImpl 注释） */
    public static final String RULE_STALE = "STALE";

    // ---------- 维度匹配模式（mes_esop_match_mode） ----------
    public static final String MODE_EXACT = "EXACT";
    public static final String MODE_ANY = "ANY";

    // ---------- 匹配请求模式（mes_esop_match_request_mode，Z06 三动作拆分） ----------
    public static final String REQUEST_FORMAL = "FORMAL";
    public static final String REQUEST_TEST = "TEST";
    public static final String REQUEST_REPLAY = "REPLAY";

    // ---------- 匹配主记录五态（mes_esop_match_status，§8.2） ----------
    public static final String MATCH_SUCCESS = "SUCCESS";
    public static final String MATCH_EMPTY = "EMPTY";
    public static final String MATCH_CONFLICT = "CONFLICT";
    public static final String MATCH_INCOMPLETE = "INCOMPLETE_CONTEXT";
    public static final String MATCH_ERROR = "ERROR";

    // ---------- 候选四态（mes_esop_candidate_status，§8.3 Q10 最终集合） ----------
    public static final String CANDIDATE_SELECTED = "SELECTED";
    public static final String CANDIDATE_VERSION_CONFLICT = "VERSION_CONFLICT";
    public static final String CANDIDATE_MISSING = "MISSING";
    public static final String CANDIDATE_REJECTED = "REJECTED";

    // ---------- 上下文来源（mes_esop_context_source） ----------
    public static final String CONTEXT_ORDER_DESIGN = "ORDER_DESIGN";
    public static final String CONTEXT_MANUAL = "MANUAL";
    public static final String CONTEXT_REPLAY = "REPLAY";

    // ---------- 执行主状态（mes_esop_exec_status） ----------
    public static final String EXEC_IN_PROGRESS = "IN_PROGRESS";
    public static final String EXEC_COMPLETED = "COMPLETED";
    public static final String EXEC_ABORTED = "ABORTED";
    public static final String EXEC_SUSPENDED = "SUSPENDED";

    // ---------- 步骤进度轴（mes_esop_step_progress_status，V01 两轴不合并） ----------
    public static final String STEP_PENDING = "PENDING";
    public static final String STEP_IN_PROGRESS = "IN_PROGRESS";
    public static final String STEP_SUBMITTED = "SUBMITTED";

    // ---------- 步骤结果轴五值（mes_esop_step_result_status） ----------
    public static final String RESULT_PASS = "PASS";
    public static final String RESULT_PARTIAL = "PARTIAL";
    public static final String RESULT_WARN_ACK = "WARN_ACK";
    public static final String RESULT_FAIL = "FAIL";
    public static final String RESULT_SKIPPED = "SKIPPED";

    public static final String CHECK_PASS = "PASS";
    public static final String CHECK_FAIL = "FAIL";

    // ---------- 证据（mes_esop_evidence_*） ----------
    public static final String EVIDENCE_BIND_BOUND = "BOUND";
    public static final String EVIDENCE_BIND_FAILED = "FAILED";
    public static final String EVIDENCE_REVIEW_PENDING = "PENDING";
    public static final String EVIDENCE_REVIEW_CONFIRMED = "CONFIRMED";
    public static final String EVIDENCE_REVIEW_REJECTED = "REJECTED";

    /** DMS 统一文件业务类型（sys_file_business_type 种子 9000201） */
    public static final String FILE_BUSINESS_TYPE_EVIDENCE = "ESOP_EVIDENCE";

    // ---------- 缺陷单（mes_esop_issue_*） ----------
    public static final String ISSUE_TYPE_CONTENT_ERROR = "CONTENT_ERROR";
    public static final String ISSUE_TYPE_NOT_MATCH_REALITY = "NOT_MATCH_REALITY";
    public static final String ISSUE_TYPE_MISSING_STEP = "MISSING_STEP";
    public static final String ISSUE_TYPE_UNCLEAR = "UNCLEAR";
    public static final String ISSUE_OPEN = "OPEN";
    public static final String ISSUE_ACKED = "ACKED";
    public static final String ISSUE_FIXING = "FIXING";
    public static final String ISSUE_CLOSED = "CLOSED";

    /** 编号中心 business_type（种子注册 ESOP_RULE/ESOP_ISSUE 两池） */
    public static final String NUMBER_RULE_APPLICABILITY = "ESOP_RULE";
    public static final String NUMBER_RULE_ISSUE = "ESOP_ISSUE";

    /** SOP 版本有效性判定结果三值（§8.5 分维输出） */
    public static final String DIM_MATCH = "MATCH";
    public static final String DIM_NO_MATCH = "NO_MATCH";
    public static final String DIM_NOT_REQUIRED = "NOT_REQUIRED";
}
