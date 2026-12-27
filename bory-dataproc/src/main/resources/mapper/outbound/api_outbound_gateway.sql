-- =====================================================================================
-- 动态外呼网关（outbound API gateway）表结构 —— MySQL 9.7 / aerps 库
--
-- 版本：V20261224_01   作者：bory   影响：仅新增表（V20261223_01 的 4 张 + 白名单 1 张），不改任何既有表
--
-- 为什么这份 DDL 放在模块资源里而不是 sql/migration/：
--   .gitignore:38 的 `sql/` 规则把仓库内任何名为 sql 的目录都排除入库（注释写明
--   「迁移资料仅本地保留」）。本文件必须被 OutboundClosedLoopTest 在 CI 里读取执行，
--   放在未入库目录会让「测试跑通」依赖某个人本地的文件 —— 正是本仓反复踩过的假绿来源。
--   运维登记脚本（sys_job / sys_menu）仍按仓库惯例放 sql/migration/，那部分不需要入库。
--
-- 三条硬口径（改表前请先读）：
--   ① 主键是雪花 BIGINT，不用 AUTO_INCREMENT：id 由 MyBatis-Plus ASSIGN_ID 生成，
--      自增会与「先取 id 再写 outbox」的插入顺序打架；19 位 id 对外一律字符串。
--   ② 时间列不写 ON UPDATE CURRENT_TIMESTAMP：状态流转高频，DB 自动填充与
--      MP 的 BoryMetaObjectHandler 两条时钟来源会互相覆盖，update_time 只由 SQL 显式写。
--   ③ CHECK 约束是状态机的最后一道防线（应用层校验可被绕过，比如手工 UPDATE），
--      MySQL 8.0.16+ 与 9.7 均强制执行；timeout_ms 的上界同时是「预算」而非「偏好」。
--
-- 布尔列一律 TINYINT 而非 TINYINT(1)：Connector/J 默认 tinyInt1isBit=true，
-- 写成 TINYINT(1) 会被映射成 Boolean，实体里是 Integer，插入直接类型不匹配。
--
-- 执行方式（需 DBA 授权，本仓不会自动执行）：
--   mysql --defaults-extra-file=/tmp/my.cnf -h$DB_HOST -P$DB_PORT -u"$DB_USER" -p"$DB_PASS" \
--         "$DB_NAME" < bory-dataproc/src/main/resources/mapper/outbound/api_outbound_gateway.sql
-- =====================================================================================

-- ---------------------------------------------------------------------------
-- 1. 任务主表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS api_outbound_task
(
    task_id             BIGINT       NOT NULL                COMMENT '雪花主键，同时是对外任务标识',
    biz_type            VARCHAR(32)  NOT NULL DEFAULT 'WEBHOOK' COMMENT '业务来源：WEBHOOK/WORKFLOW/MANUAL/INTEGRATION',
    biz_trace_id        VARCHAR(64)                          COMMENT '业务单据号，排障串联用（不参与判定）',
    tenant_id           VARCHAR(64)  NOT NULL                COMMENT '租户，配额与白名单的唯一依据',
    idempotency_key     VARCHAR(128)                         COMMENT '业务幂等键；NULL 允许（无幂等需求的投递）',

    target_scheme       VARCHAR(16)  NOT NULL DEFAULT 'https' COMMENT '目标协议，落库前已按白名单校验',
    target_host         VARCHAR(253) NOT NULL                COMMENT '目标主机（IDN 已转小写 punycode/ascii）',
    target_port         INT                                  COMMENT '目标端口；NULL 表示 scheme 默认端口',
    target_path         VARCHAR(1024) NOT NULL DEFAULT '/'   COMMENT '路径（不含 query）',
    query_params        MEDIUMTEXT                           COMMENT '结构化查询参数 JSON，执行阶段再编码',

    http_method         VARCHAR(10)  NOT NULL                COMMENT 'HTTP 方法（大写）',
    request_headers     MEDIUMTEXT                           COMMENT '请求头 JSON；凭据类头在投递时已剥离',
    body_content_type   VARCHAR(64)                          COMMENT '请求体内容类型',
    request_body        MEDIUMTEXT                           COMMENT '请求体（规范 JSON 文本）',
    body_sha256         CHAR(64)                             COMMENT '请求体字节层摘要，签名与对账基准',

    auth_type           VARCHAR(32)  NOT NULL DEFAULT 'NONE' COMMENT '鉴权策略类型，发送瞬间由策略解析',
    credential_key      VARCHAR(128)                         COMMENT '凭据引用键（不是凭据本身）',

    timeout_ms          INT          NOT NULL DEFAULT 10000  COMMENT '单次超时预算',
    max_attempts        INT          NOT NULL DEFAULT 5,

    status              VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                                            COMMENT 'PENDING/RUNNING/RETRY_WAIT/SUCCESS/FAILED_PERMANENT/DEAD_LETTER/CANCELLED',
    attempt_no          INT          NOT NULL DEFAULT 0      COMMENT '已尝试次数，领取时自增；本地限流会退还',
    next_retry_time     DATETIME(3)  NOT NULL                COMMENT '下次可执行时刻（DB 时钟口径）',

    lock_owner          VARCHAR(64)                          COMMENT '当前持有者（仅排障归因，不参与正确性）',
    lease_token         VARCHAR(64)                          COMMENT ' fencing 令牌，每次领取新生成',
    lock_until          DATETIME(3)                          COMMENT '租约到期时刻，超时由清扫任务回收',

    last_status_code    INT                                  COMMENT '最近一次对端状态码',
    last_outcome        VARCHAR(32)                          COMMENT '最近一次结局枚举名',
    last_error_code     VARCHAR(64)                          COMMENT '稳定错误码（机器可读）',
    last_error_msg      VARCHAR(512)                         COMMENT '脱敏文案，禁止出现内网地址/堆栈',
    last_retry_after_ms INT                                  COMMENT '对端 Retry-After（已夹上限）',
    response_bytes      INT                                  COMMENT '实际读取响应字节数（可能被上限截断）',
    response_truncated  TINYINT      NOT NULL DEFAULT 0      COMMENT '1=响应超上限被截断，不能当完整报文',
    duration_ms         INT                                  COMMENT '最近一次耗时',

    create_by           VARCHAR(64)                          COMMENT '创建人（系统投递写 SYSTEM）',
    create_time         DATETIME(3)  NOT NULL                COMMENT '创建时刻（DB 时钟），归档清理以它为界',
    update_by           VARCHAR(64)                          COMMENT '最后更新人',
    update_time         DATETIME(3)                          COMMENT '最后更新时刻，仅由 SQL 显式写',
    remark              VARCHAR(500)                         COMMENT '备注',

    CONSTRAINT pk_api_outbound_task PRIMARY KEY (task_id),
    CONSTRAINT ck_outb_status CHECK (status IN
        ('PENDING', 'RUNNING', 'RETRY_WAIT', 'SUCCESS', 'FAILED_PERMANENT', 'DEAD_LETTER', 'CANCELLED')),
    CONSTRAINT ck_outb_timeout CHECK (timeout_ms BETWEEN 200 AND 30000),
    CONSTRAINT ck_outb_attempts CHECK (max_attempts BETWEEN 1 AND 20),
    CONSTRAINT ck_outb_attempt_no CHECK (attempt_no >= 0),
    CONSTRAINT ck_outb_truncated CHECK (response_truncated IN (0, 1))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '动态外呼任务主表（状态机 + 租约）';

-- 到期扫描：调度器每 2s 跑一次，必须是 (status, next_retry_time) 前缀索引，
-- 否则会退化成全表扫 + filesort，队列一深就把整张表锁住。
CREATE INDEX idx_outb_due ON api_outbound_task (status, next_retry_time);
CREATE INDEX idx_outb_lease ON api_outbound_task (status, lock_until);
CREATE INDEX idx_outb_tenant_status ON api_outbound_task (tenant_id, status);
CREATE INDEX idx_outb_host_time ON api_outbound_task (target_host, create_time);
CREATE INDEX idx_outb_trace ON api_outbound_task (biz_trace_id);

-- 幂等的权威实现：先查后插只挡顺序重复，并发下必须靠唯一索引兜底。
-- MySQL 唯一索引允许多个 NULL，因此不带幂等键的投递不受影响。
CREATE UNIQUE INDEX uk_outb_idempotency ON api_outbound_task (tenant_id, idempotency_key);

-- ---------------------------------------------------------------------------
-- 2. 归档表：列定义必须与主表逐列同序同型
--    清理用 INSERT INTO ... SELECT（不指定列名），列序一变就把数据写进错误的列。
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS api_outbound_task_history LIKE api_outbound_task;

-- CREATE TABLE ... LIKE 会原样复制主表的幂等唯一索引；归档表跨时间可复用同一幂等键，
-- 继承该唯一索引会让归档 INSERT 撞键失败，因此建表后显式移除（普通查询索引保留）。
ALTER TABLE api_outbound_task_history DROP INDEX uk_outb_idempotency;

-- ---------------------------------------------------------------------------
-- 3. 尝试历史（只追加）：重试轨迹、签名对账、SLI 的唯一数据源
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS api_outbound_attempt
(
    attempt_id      BIGINT      NOT NULL                COMMENT '雪花主键',
    task_id         BIGINT      NOT NULL                COMMENT '所属任务',
    attempt_no      INT         NOT NULL                COMMENT '第几次尝试（与领取时的自增值一致）',
    started_time    DATETIME(3) NOT NULL                COMMENT '领取时刻',
    finished_time   DATETIME(3)                         COMMENT '结束时刻',
    status_code     INT                                 COMMENT '对端状态码，未拿到响应时写合成码',
    outcome         VARCHAR(32) NOT NULL                COMMENT '结局枚举名',
    error_code      VARCHAR(64)                         COMMENT '稳定错误码',
    duration_ms     INT                                 COMMENT '本次耗时',
    response_bytes  INT                                 COMMENT '本次读取字节数',
    truncated       TINYINT     NOT NULL DEFAULT 0      COMMENT '1=响应被截断',
    retry_after_ms  INT                                 COMMENT '对端 Retry-After 原值（已夹上限）',
    request_sha256  CHAR(64)                            COMMENT '本次请求体摘要，与对端对账用',
    worker_id       VARCHAR(64)                         COMMENT '执行实例标识',
    create_time     DATETIME(3) NOT NULL                COMMENT '写入时刻',

    CONSTRAINT pk_api_outbound_attempt PRIMARY KEY (attempt_id),
    CONSTRAINT ck_attempt_truncated CHECK (truncated IN (0, 1)),
    CONSTRAINT ck_attempt_no CHECK (attempt_no >= 1)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '外呼尝试历史（追加表，不清理单行，随任务批量归档）';

CREATE INDEX idx_attempt_task ON api_outbound_attempt (task_id, attempt_no);
CREATE INDEX idx_attempt_time ON api_outbound_attempt (create_time);

-- ---------------------------------------------------------------------------
-- 3.1 尝试历史归档表：列定义与 api_outbound_attempt 逐列一致（CREATE TABLE ... LIKE）
--     清理任务行时必须在同一事务内先归档 attempt 行，否则 attempt 删除即永久丢失。
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS api_outbound_attempt_history LIKE api_outbound_attempt;

-- ---------------------------------------------------------------------------
-- 4. 事务性 Outbox：替代「写表 + 发 MQ」双写
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS api_outbound_outbox
(
    id                BIGINT      NOT NULL                COMMENT '雪花主键',
    task_id           BIGINT      NOT NULL                COMMENT '关联任务',
    event_type        VARCHAR(64) NOT NULL                COMMENT '事件类型，如 TASK_SUBMITTED',
    payload_json      MEDIUMTEXT  NOT NULL                COMMENT '事件载荷（只放标识与摘要，不放报文）',
    status            VARCHAR(20) NOT NULL DEFAULT 'NEW'  COMMENT 'NEW/PUBLISHING/PUBLISHED/FAILED',
    publish_attempt   INT         NOT NULL DEFAULT 0      COMMENT '投递尝试次数',
    lease_until       DATETIME(3)                         COMMENT 'PUBLISHING 租约到期时刻（到期后可被其他实例抢占；NULL 视为已过期）',
    lease_owner       VARCHAR(64)                         COMMENT 'PUBLISHING 租约持有者（排障归因与 fencing 辅助）',
    next_attempt_time DATETIME(3) NOT NULL                COMMENT '下次投递时刻',
    publish_time      DATETIME(3)                         COMMENT '成功投递时刻',
    last_error        VARCHAR(512)                        COMMENT '最近一次投递失败原因',
    create_time       DATETIME(3) NOT NULL                COMMENT '创建时刻',
    update_time       DATETIME(3)                         COMMENT '更新时刻（仅 SQL 显式写）',

    CONSTRAINT pk_api_outbound_outbox PRIMARY KEY (id),
    CONSTRAINT ck_outbox_status CHECK (status IN ('NEW', 'PUBLISHING', 'PUBLISHED', 'FAILED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '外呼事件发件箱（与任务同事务写入）';

CREATE INDEX idx_outbox_due ON api_outbound_outbox (status, next_attempt_time);
CREATE INDEX idx_outbox_lease ON api_outbound_outbox (status, lease_until);
CREATE INDEX idx_outbox_task ON api_outbound_outbox (task_id);

-- ---------------------------------------------------------------------------
-- 5. 租户出网白名单（动态层）
--
--    与 application.yml 的 bory.outbound.policy.tenant-allowlist 是「动态优先、静态兜底」：
--    本表里有该租户的启用行就以本表为准，一条都没有才回退 YAML，两边都空仍然拒
--    （TENANT_NOT_CONFIGURED）。放行一个新对端因此不再需要改配置发版。
--
--    刻意不设 del_flag：唯一索引必须绝对成立。软删行留在索引里会让「删掉再登记同名模式」
--    直接撞唯一键，而本仓已经反复踩过「逻辑删除 + 唯一索引」这一坑（见删除日志表口径）。
--    要收紧一条模式用 status='1' 停用（保留行与登记痕迹），要清掉就物理删。
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS api_outbound_allowlist
(
    allowlist_id  BIGINT       NOT NULL                COMMENT '雪花主键',
    tenant_id     VARCHAR(64)  NOT NULL                COMMENT '租户，与 api_outbound_task.tenant_id 同口径',
    host_pattern  VARCHAR(253) NOT NULL                COMMENT 'host 模式：精确名或 *.example.com（只匹配子域，不含端口与路径）',
    status        CHAR(1)      NOT NULL DEFAULT '0'    COMMENT '0=启用 1=停用；停用行不参与判定',
    create_by     VARCHAR(64)                          COMMENT '登记人（放开出网目标属于安全变更，必须留名）',
    create_time   DATETIME(3)  NOT NULL                COMMENT '登记时刻（DB 时钟）',
    update_by     VARCHAR(64)                          COMMENT '最后更新人',
    update_time   DATETIME(3)                          COMMENT '最后更新时刻，仅由 SQL 显式写',
    remark        VARCHAR(500)                         COMMENT '备注：来源工单/对端系统名',

    CONSTRAINT pk_api_outbound_allowlist PRIMARY KEY (allowlist_id),
    CONSTRAINT ck_allow_status CHECK (status IN ('0', '1')),
    CONSTRAINT ck_allow_tenant CHECK (length(trim(tenant_id)) > 0),
    CONSTRAINT ck_allow_pattern CHECK (length(host_pattern) BETWEEN 1 AND 253)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '外呼租户域名白名单（动态层，改表即生效，不需重启）';

-- 读取路径是「按租户取启用模式」，(tenant_id, status) 前缀直接覆盖；
-- 唯一键同时挡掉重复登记 —— 两条同模式不会放大权限，但会让「谁放开的」查不清。
CREATE UNIQUE INDEX uk_allow_tenant_pattern ON api_outbound_allowlist (tenant_id, host_pattern);
CREATE INDEX idx_allow_tenant_status ON api_outbound_allowlist (tenant_id, status);

