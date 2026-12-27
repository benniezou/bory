package com.bory.sop.support;

/**
 * SOP 域常量（编号业务类型、DMS 业务类型、事件名、状态值域等）。
 * <p>状态值域与 {@code sql/sop/02_sop_v1_seed.sql} 字典逐项一致（PM-68B 修正：值走字典，
 * 业务分类枚举不进 CHECK）。</p>
 */
public final class SopConstants
{
    private SopConstants()
    {
    }

    /** 主档状态：启用（只表达文件停用，与版本状态不得互推，X10） */
    public static final String MASTER_ACTIVE = "ACTIVE";
    public static final String MASTER_DISABLED = "DISABLED";
    public static final String MASTER_ARCHIVED = "ARCHIVED";

    /** 分类/策略通用启停 */
    public static final String ENABLED = "ENABLED";
    public static final String DISABLED = "DISABLED";

    /** 审核结论（不是版本状态，X01/X02） */
    public static final String REVIEW_APPROVED = "APPROVED";
    public static final String REVIEW_REJECTED = "REJECTED";
    public static final String REVIEW_RETURNED = "RETURNED";
    /** 提交占位结论（review_order=0 流水头行，携带冻结策略快照，非审核结论——自裁决策项） */
    public static final String SUBMITTED = "SUBMITTED";

    /** 发布类型/状态（sop_release，独立于版本生命周期，I3） */
    public static final String RELEASE_NORMAL = "NORMAL";
    public static final String RELEASE_EMERGENCY = "EMERGENCY";
    public static final String RELEASE_ROLLBACK = "ROLLBACK";
    public static final String RELEASE_PUBLISHED = "PUBLISHED";
    public static final String RELEASE_CANCELLED = "CANCELLED";

    /** 签收状态（永不删除只置过期，G08） */
    public static final String ACK_PENDING = "PENDING";
    public static final String ACK_ACKED = "ACKED";
    public static final String ACK_EXPIRED = "EXPIRED";
    public static final String ACK_EXPIRE_SUPERSEDED = "SUPERSEDED";
    public static final String ACK_EXPIRE_SUSPENDED = "SUSPENDED";
    public static final String ACK_EXPIRE_RETIRED = "RETIRED";
    public static final String ACK_EXPIRE_MANUAL = "MANUAL";

    /** 打印回收状态 */
    public static final String PRINT_ISSUED = "ISSUED";
    public static final String PRINT_RECOVERED = "RECOVERED";
    public static final String PRINT_LOST = "LOST";

    /** 快照生成来源 */
    public static final String SNAPSHOT_FROM_SUBMIT = "SUBMIT";
    public static final String SNAPSHOT_FROM_REVIEW = "REVIEW";
    public static final String SNAPSHOT_FROM_PUBLISH = "PUBLISH";

    /** 快照结构版本（LONGTEXT 快照 + hash 惯例，PM-68B 三.3） */
    public static final String SNAPSHOT_SCHEMA_VERSION = "SOP_SNAPSHOT_V1";

    /** 策略兜底编码（G3 纪律：必须预置且 ENABLED） */
    public static final String POLICY_DEFAULT = "DEFAULT";

    /** 暂停原因前缀：内容错误类（G07 双情形①——禁止恢复，必须新版本） */
    public static final String SUSPEND_REASON_CONTENT_ERROR_PREFIX = "内容错误";

    /** 编码中心业务类型（§11/惯例 §9：sys_number_rule 编码中心，不用应用拼串） */
    public static final String NUMBER_SOP_MASTER = "SOP_MASTER";
    public static final String NUMBER_SOP_RELEASE = "SOP_RELEASE";
    public static final String NUMBER_SOP_PRINT = "SOP_PRINT";
    public static final String NUMBER_SOP_TRAINING = "SOP_TRAINING";

    /** DMS 文件业务类型（sys_file_business_type 种子须一致） */
    public static final String FILE_BUSINESS_VERSION = "SOP_VERSION";
    public static final String FILE_BUSINESS_STANDARD = "SOP_STANDARD";
    public static final String FILE_ATTACHMENT_MEDIA = "MEDIA";
    public static final String FILE_ATTACHMENT_EVIDENCE = "EVIDENCE";
    public static final String FILE_ATTACHMENT_REFERENCE = "REFERENCE";

    /** 领域事件名（Outbox 口径：消费侧通知/影响分析/规则STALE/签收过期全部异步） */
    public static final String EVENT_VERSION_PUBLISHED = "SOP_VERSION_PUBLISHED";
    public static final String EVENT_VERSION_SUSPENDED = "SOP_VERSION_SUSPENDED";
    public static final String EVENT_VERSION_RETIRED = "SOP_VERSION_RETIRED";

    /** T3 签收过期单批上限（LIMIT 500 分批，G08） */
    public static final int ACK_EXPIRE_BATCH_SIZE = 500;

    /** T2 单轮处理上限 */
    public static final int EFFECTIVE_SWITCH_BATCH_SIZE = 200;

    /** 列表分页上限（Controller 惯例） */
    public static final int MAX_PAGE_SIZE = 200;
}
