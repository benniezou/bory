-- ============================================================================
-- 20261227_outbound_outbox_lease.sql
-- R8-OUTBOUND-5：外呼 Outbox 增加租约列，支持崩溃后 PUBLISHING 回收与 attempt fencing
--   背景：
--     1) api_outbound_outbox 原只有 status/publish_attempt，没有租约；
--        进程在 PUBLISHING 阶段崩溃后事件会永久卡死，其他实例无法安全接管。
--     2) 资源脚本已补 lease_until / lease_owner 与 idx_outbox_lease，但存量库不会自动重放。
--   执行库：aerps（需用户放行正式库 DDL 写入，执行前备份并走 deploy/scripts/register-migration.sh 登记）
--   幂等：列与索引均先查 information_schema，已存在则 0 变更，可重复执行。
--   回滚（确认无业务影响时手工执行）：
--     ALTER TABLE api_outbound_outbox DROP INDEX idx_outbox_lease;
--     ALTER TABLE api_outbound_outbox DROP COLUMN lease_owner, DROP COLUMN lease_until;
--     （回滚前请确认没有实例在依赖租约回收逻辑运行）
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) lease_until：PUBLISHING 租约到期时刻，NULL 视为已过期 ----------
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'api_outbound_outbox'
    AND COLUMN_NAME = 'lease_until'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `api_outbound_outbox` ADD COLUMN `lease_until` DATETIME(3) NULL DEFAULT NULL COMMENT ''PUBLISHING 租约到期时刻（到期后可被其他实例抢占；NULL 视为已过期）'' AFTER `publish_attempt`',
  'SELECT ''api_outbound_outbox.lease_until exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 2) lease_owner：租约持有者，排障归因与 fencing 辅助 ----------
SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'api_outbound_outbox'
    AND COLUMN_NAME = 'lease_owner'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `api_outbound_outbox` ADD COLUMN `lease_owner` VARCHAR(64) NULL DEFAULT NULL COMMENT ''PUBLISHING 租约持有者（排障归因与 fencing 辅助）'' AFTER `lease_until`',
  'SELECT ''api_outbound_outbox.lease_owner exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 3) idx_outbox_lease：租约回收查询索引 ----------
SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'api_outbound_outbox'
    AND INDEX_NAME = 'idx_outbox_lease'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `api_outbound_outbox` ADD INDEX `idx_outbox_lease` (`status`, `lease_until`)',
  'SELECT ''api_outbound_outbox.idx_outbox_lease exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 自校验（只读，执行后跑） ============
-- 1) 两列均存在（期望 col_cnt = 2）
-- SELECT COUNT(*) AS col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_outbox'
--    AND column_name IN ('lease_until', 'lease_owner');
-- 2) 索引存在（复合索引含 2 列，期望 idx_cnt = 1、idx_rows = 2）
-- SELECT COUNT(DISTINCT index_name) AS idx_cnt, COUNT(*) AS idx_rows FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_outbox'
--    AND index_name = 'idx_outbox_lease';
-- 3) 台账登记行存在（执行 register-migration.sh 后）
-- SELECT script_name, status, script_sha256 FROM sys_schema_migration
--  WHERE script_name = 'sql/migration/20261227_outbound_outbox_lease.sql';
