-- ============================================================================
-- 20261225_outbound_allowlist_table.sql
-- R10-1：为外呼动态白名单补一支独立、可幂等重放的建表脚本（aerps 正式库当前无此表）
--   背景：api_outbound_allowlist 的 DDL 原先只追加在资源脚本
--         bory-dataproc/src/main/resources/mapper/outbound/api_outbound_gateway.sql（:178-201），
--         但该资源脚本已在 sys_schema_migration 以旧 sha 登记 APPLIED，重放保护不会补建表；
--         放行脚本 20261224_outbound_allowlist_export_menu.sql 只含两条 sys_menu INSERT，不含建表。
--         后果：AllowlistTargetPolicy 查表抛异常后 fail-closed 返回空名单，发版后所有外呼被拒。
--   台账对账（2026-12-25 实测，只读）：
--     sys_schema_migration id=278 script_sha256=249705b7fa4ef5aa399b4292d83b076d3595df0e232ed760e320a8f98e22f799
--     资源脚本现值 sha256=a7a28e238c4ba7325a2ca156a38098f691dcf7586183f69685d750e8f6def516（已漂移）
--     —— 本脚本独立登记后，资源脚本台账 sha 需由发布人在执行窗口一并核对更正，勿以新名重放旧 DDL。
--   执行库：aerps（需用户放行正式库 DDL 写入，执行前备份并走 deploy/scripts/register-migration.sh 登记）
--   幂等：CREATE TABLE IF NOT EXISTS 且索引内联在建表语句，重复执行 0 变更；
--         表已存在时不会因索引重复创建报错。
--   回滚（确认无业务数据时手工执行）：DROP TABLE IF EXISTS api_outbound_allowlist;
-- ============================================================================
SET NAMES utf8mb4;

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
    CONSTRAINT ck_allow_pattern CHECK (length(host_pattern) BETWEEN 1 AND 253),
    UNIQUE KEY uk_allow_tenant_pattern (tenant_id, host_pattern),
    KEY idx_allow_tenant_status (tenant_id, status)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT = '外呼租户域名白名单（动态层，改表即生效，不需重启）';

-- ============ 自校验（只读，执行后跑） ============
-- 1) 表已存在：tbl_cnt = 1
-- SELECT COUNT(*) AS tbl_cnt FROM information_schema.tables
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_allowlist';
-- 2) 索引齐备：主键 + uk_allow_tenant_pattern(唯一) + idx_allow_tenant_status(普通)
-- SELECT index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
--   FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_allowlist'
--  GROUP BY index_name, non_unique;
-- 3) 台账登记行存在（执行 register-migration.sh 后）
-- SELECT script_name, status, script_sha256 FROM sys_schema_migration
--  WHERE script_name = 'sql/migration/20261225_outbound_allowlist_table.sql';
