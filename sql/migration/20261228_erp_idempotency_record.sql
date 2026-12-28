-- ============================================================================
-- 20261228_erp_idempotency_record.sql
-- 单机单据保存/红冲幂等持久化：新增 erp_idempotency_record
--   三态 status = IN_PROGRESS / COMPLETED / FAILED；
--   request_hash 防同 Key 错参复用；locked_until 处理租约防 IN_PROGRESS 永久锁死；
--   expires_at 结果留存到期后由应用层按 1000 行分批清理终态记录。
--   应用层兼容扩展列：token（持有者栅栏令牌）、http_status、response_json（精确响应回放）。
--   执行库：aerps（执行前备份并走 deploy/scripts/register-migration.sh 登记）
--   幂等：CREATE TABLE IF NOT EXISTS 且索引内联在建表语句，重复执行 0 变更。
--   回滚（确认无数据时手工执行）：DROP TABLE IF EXISTS erp_idempotency_record;
-- ============================================================================
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS erp_idempotency_record
(
    idem_key         VARCHAR(128) NOT NULL                COMMENT '幂等键（PENDING 状态键摘要，主键防并发占坑）',
    biz_type         VARCHAR(32)  NOT NULL                COMMENT '业务类型（由请求路径/业务标识生成）',
    biz_id           BIGINT       NOT NULL DEFAULT 0      COMMENT '业务单据主键（无则 0）',
    request_hash     VARCHAR(64)  NOT NULL                COMMENT '请求方法+路径+查询串+请求体摘要，防同 Key 错参复用',
    status           VARCHAR(16)  NOT NULL                COMMENT 'IN_PROGRESS=处理中 COMPLETED=已完成 FAILED=失败可重试',
    response_code    VARCHAR(32)                          COMMENT '结果响应码（如 200 / LEASE_EXPIRED / RELEASED）',
    response_summary VARCHAR(512)                         COMMENT '结果响应摘要（COMPLETED 时用于回放提示）',
    locked_until     TIMESTAMP    NOT NULL                COMMENT '处理租约到期时间，超时 IN_PROGRESS 由清理任务回收',
    expires_at       TIMESTAMP    NOT NULL                COMMENT '记录留存到期时间，过期终态由分批清理删除',
    created_by       BIGINT       NOT NULL DEFAULT 0      COMMENT '发起用户ID（匿名/系统为 0）',
    created_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_time     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',

    token            VARCHAR(64)  NOT NULL                COMMENT '持有者栅栏令牌，完成/释放时校验归属',
    http_status      INT                                  COMMENT '成功响应 HTTP 状态码（COMPLETED 时写入）',
    response_json    MEDIUMTEXT                           COMMENT '成功响应 JSON 快照（COMPLETED 时写入用于精确回放）',

    CONSTRAINT pk_erp_idem_record PRIMARY KEY (idem_key),
    CONSTRAINT ck_erp_idem_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'FAILED')),
    KEY idx_erp_idem_expire (expires_at),
    KEY idx_erp_idem_lock (status, locked_until)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '单据幂等记录（防重占坑、租约回收与分批清理）';

-- ============ 应用层清理口径（由 IdempotencyCleanupScheduler 02:30 执行） ============
-- 1) 回收超时租约僵尸记录：
-- UPDATE erp_idempotency_record
--    SET status = 'FAILED', response_code = 'LEASE_EXPIRED', locked_until = :nowTime, updated_time = :nowTime
--  WHERE status = 'IN_PROGRESS' AND locked_until <= :nowTime;
-- 2) 分批删除过期终态记录（避免依赖特定方言的子查询分页删除，先查主键再按主键删）：
-- SELECT idem_key FROM erp_idempotency_record
--  WHERE expires_at <= :nowTime AND status IN ('COMPLETED', 'FAILED')
--  ORDER BY expires_at ASC LIMIT 1000;
-- DELETE FROM erp_idempotency_record
--  WHERE idem_key IN (:batchKeys) AND expires_at <= :nowTime AND status IN ('COMPLETED', 'FAILED');

-- ============ 自校验（只读，执行后跑） ============
-- 1) 表已存在：tbl_cnt = 1
-- SELECT COUNT(*) AS tbl_cnt FROM information_schema.tables
--  WHERE table_schema = DATABASE() AND table_name = 'erp_idempotency_record';
-- 2) 索引齐备：pk_erp_idem_record(idem_key)、idx_erp_idem_expire(expires_at)、idx_erp_idem_lock(status, locked_until)
-- SELECT index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
--   FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'erp_idempotency_record'
--  GROUP BY index_name, non_unique;
-- 3) 三态约束生效：仅允许 IN_PROGRESS / COMPLETED / FAILED
-- SELECT constraint_name, check_clause FROM information_schema.check_constraints
--  WHERE constraint_schema = DATABASE() AND constraint_name = 'ck_erp_idem_status';
-- 4) 台账登记行存在（执行 register-migration.sh 后）
-- SELECT script_name, status, script_sha256 FROM sys_schema_migration
--  WHERE script_name = 'sql/migration/20261228_erp_idempotency_record.sql';
