-- ============================================================================
-- 20261225_outbound_archive_history_fix.sql
-- R8-OUTBOUND-3（残余）：补齐外呼归档历史表结构，修复历史表继承幂等唯一索引
--   背景：
--     1) 资源脚本新增 api_outbound_attempt_history（CREATE TABLE ... LIKE api_outbound_attempt），
--        但正式库已建过 4 张 api_outbound_* 表，资源脚本按旧 sha 登记 APPLIED 不会重放补建；
--        RetentionCleaner 默认 archiveEnabled=true，存量库未建该表会让历史清理事务失败。
--     2) api_outbound_task_history 由 CREATE TABLE ... LIKE api_outbound_task 建出，
--        MySQL 会一并复制 uk_outb_idempotency(tenant_id, idempotency_key)；
--        归档表跨时间允许复用同一幂等键，继承唯一索引会让归档 INSERT 撞键。
--   执行库：aerps（需用户放行正式库 DDL 写入，执行前备份并走 deploy/scripts/register-migration.sh 登记）
--   幂等：建表 IF NOT EXISTS；删除索引前查 information_schema.STATISTICS，重复执行 0 变更。
--   回滚（确认无业务影响时手工执行）：
--     DROP TABLE IF EXISTS api_outbound_attempt_history;
--     ALTER TABLE api_outbound_task_history
--       ADD UNIQUE INDEX uk_outb_idempotency (tenant_id, idempotency_key);
--     （回滚第 2 条前须确认归档表无重复幂等键，否则会因重复数据失败）
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 两张归档表存在性兜底 ----------
CREATE TABLE IF NOT EXISTS api_outbound_task_history LIKE api_outbound_task;
CREATE TABLE IF NOT EXISTS api_outbound_attempt_history LIKE api_outbound_attempt;

-- ---------- 2) 移除任务归档表继承的幂等唯一索引 ----------
SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'api_outbound_task_history'
    AND INDEX_NAME = 'uk_outb_idempotency'
);
SET @ddl := IF(
  @idx_exists > 0,
  'ALTER TABLE `api_outbound_task_history` DROP INDEX `uk_outb_idempotency`',
  'SELECT ''api_outbound_task_history.uk_outb_idempotency absent'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 自校验（只读，执行后跑） ============
-- 1) 两张归档表均存在（期望 tbl_cnt = 2）
-- SELECT COUNT(*) AS tbl_cnt FROM information_schema.tables
--  WHERE table_schema = DATABASE()
--    AND table_name IN ('api_outbound_task_history', 'api_outbound_attempt_history');
-- 2) 任务归档表已无幂等唯一索引（期望 idx_cnt = 0），且列集与主表一致
-- SELECT COUNT(*) AS idx_cnt FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_task_history'
--    AND index_name = 'uk_outb_idempotency';
-- SELECT COUNT(*) AS task_col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_task';
-- SELECT COUNT(*) AS task_history_col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_task_history';
-- SELECT COUNT(*) AS attempt_col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_attempt';
-- SELECT COUNT(*) AS attempt_history_col_cnt FROM information_schema.columns
--  WHERE table_schema = DATABASE() AND table_name = 'api_outbound_attempt_history';
-- 3) 台账登记行存在（执行 register-migration.sh 后）
-- SELECT script_name, status, script_sha256 FROM sys_schema_migration
--  WHERE script_name = 'sql/migration/20261225_outbound_archive_history_fix.sql';
