-- ============================================================================
-- 20261228_erp_reconcile_audit.sql
-- 单机库存对账防重：新增 erp_reconcile_audit，以唯一键 (reconcile_date, window_type)
--   约束同日同窗口单条审计记录，配合进程内互斥与审计状态条件更新，避免重启后重复跑批/告警。
--   执行库：aerps（执行前备份并走 deploy/scripts/register-migration.sh 登记）
--   幂等：CREATE TABLE IF NOT EXISTS 且索引内联在建表语句，重复执行 0 变更。
--   回滚（确认无数据时手工执行）：DROP TABLE IF EXISTS erp_reconcile_audit;
-- ============================================================================
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS erp_reconcile_audit
(
    id             BIGINT        NOT NULL                COMMENT '雪花主键',
    reconcile_date DATE          NOT NULL                COMMENT '被对账业务日期（Asia/Shanghai）',
    window_type    VARCHAR(16)   NOT NULL                COMMENT '窗口类型：DAILY=每日全量窗口',
    window_start   DATETIME(3)   NOT NULL                COMMENT '对账窗口开始（左闭）',
    window_end     DATETIME(3)   NOT NULL                COMMENT '对账窗口结束（右开）',
    status         VARCHAR(16)   NOT NULL                COMMENT 'RUNNING=执行中 SUCCESS=成功 PARTIAL_FAILED=部分仓库失败 FAILED=失败可重试',
    batch_id       VARCHAR(40)                           COMMENT '对账批次号（SUCCESS/PARTIAL_FAILED 时写入）',
    diff_count     INT                                   COMMENT '差异条数（SUCCESS/PARTIAL_FAILED 时写入）',
    matched        TINYINT(1)                            COMMENT '是否无差异（SUCCESS/PARTIAL_FAILED 时写入）',
    report_json    JSON                                  COMMENT '对账报告 JSON 快照（SUCCESS/PARTIAL_FAILED 时写入）',
    error_message  VARCHAR(1000)                         COMMENT '失败原因或失败仓库摘要（PARTIAL_FAILED/FAILED 时写入）',
    started_at     DATETIME(3)   NOT NULL                COMMENT '本轮开始时间',
    finished_at    DATETIME(3)                           COMMENT '本轮结束时间（SUCCESS/PARTIAL_FAILED/FAILED）',
    create_time    DATETIME(3)   NOT NULL                COMMENT '创建时间',
    update_time    DATETIME(3)   NOT NULL                COMMENT '更新时间',

    CONSTRAINT pk_erp_reconcile_audit PRIMARY KEY (id),
    CONSTRAINT ck_reconcile_status CHECK (status IN ('RUNNING', 'SUCCESS', 'PARTIAL_FAILED', 'FAILED')),
    CONSTRAINT uk_reconcile_date_type UNIQUE (reconcile_date, window_type),
    KEY idx_reconcile_status (status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '库存台账每日对账审计（单机防重）';

-- ============ 自校验（只读，执行后跑） ============
-- 1) 表已存在：tbl_cnt = 1
-- SELECT COUNT(*) AS tbl_cnt FROM information_schema.tables
--  WHERE table_schema = DATABASE() AND table_name = 'erp_reconcile_audit';
-- 2) 索引齐备：主键 + uk_reconcile_date_type(唯一) + idx_reconcile_status(普通)
-- SELECT index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
--   FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'erp_reconcile_audit'
--  GROUP BY index_name, non_unique;
-- 3) 台账登记行存在（执行 register-migration.sh 后）
-- SELECT script_name, status, script_sha256 FROM sys_schema_migration
--  WHERE script_name = 'sql/migration/20261228_erp_reconcile_audit.sql';
