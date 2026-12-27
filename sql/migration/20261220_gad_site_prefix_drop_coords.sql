-- 20261220_gad_site_prefix_drop_coords.sql
-- 背景：GAD 地点档案三张表统一加 gad_ 前缀，并删除经度、纬度字段：
--   site → gad_site、site_change_log → gad_site_change_log、site_usage → gad_site_usage。
-- 范围：仅重命名三张表并删除 gad_site.longitude / gad_site.latitude；
--   不修改历史迁移脚本（那些脚本已按原 SHA 登记在 sys_schema_migration）。
-- 说明：
--   1) 表改名保留数据、主键/索引、生成列与触发器绑定；gad_site_change_log 的两条
--      BEFORE UPDATE / BEFORE DELETE 触发器随表指向新表名。
--   2) longitude / latitude 当前无索引、视图、生成列依赖；删除前按 information_schema 判定。
-- 执行前备份：deploy/backups/20261220_site_before_gad_rename.sql.gz（含 .sha256）
-- 幂等：所有 DDL 均由 information_schema 判定后动态执行，可重复执行。
-- 回滚：从备份恢复三张表原名；或手工将三张表 RENAME 回旧名并补回经纬度列。
SET NAMES utf8mb4;

-- ============ 1. 地点主表 site -> gad_site ============
SET @old_exists := (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'site');
SET @new_exists := (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site');
SET @ddl := IF(@old_exists > 0 AND @new_exists = 0,
    'ALTER TABLE `site` RENAME TO `gad_site`',
    'SELECT ''site -> gad_site skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 2. 变更日志表 site_change_log -> gad_site_change_log ============
SET @old_exists := (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'site_change_log');
SET @new_exists := (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site_change_log');
SET @ddl := IF(@old_exists > 0 AND @new_exists = 0,
    'ALTER TABLE `site_change_log` RENAME TO `gad_site_change_log`',
    'SELECT ''site_change_log -> gad_site_change_log skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 3. 用途配置表 site_usage -> gad_site_usage ============
SET @old_exists := (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'site_usage');
SET @new_exists := (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site_usage');
SET @ddl := IF(@old_exists > 0 AND @new_exists = 0,
    'ALTER TABLE `site_usage` RENAME TO `gad_site_usage`',
    'SELECT ''site_usage -> gad_site_usage skipped'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 4. 删除 gad_site.longitude / latitude ============
SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site' AND COLUMN_NAME = 'longitude');
SET @ddl := IF(@col_exists > 0,
    'ALTER TABLE `gad_site` DROP COLUMN `longitude`',
    'SELECT ''gad_site.longitude absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site' AND COLUMN_NAME = 'latitude');
SET @ddl := IF(@col_exists > 0,
    'ALTER TABLE `gad_site` DROP COLUMN `latitude`',
    'SELECT ''gad_site.latitude absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 5. 后置校验（只读） ============
-- 预期：gad_site/gad_site_change_log/gad_site_usage 均存在，legacy_site_tables_left=0，
--       coordinates_left=0，site_change_log_triggers=2，三张表行数不变。
SELECT 'gad_site_exists' AS chk, COUNT(*) AS cnt
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site'
UNION ALL
SELECT 'gad_site_change_log_exists', COUNT(*)
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site_change_log'
UNION ALL
SELECT 'gad_site_usage_exists', COUNT(*)
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site_usage'
UNION ALL
SELECT 'legacy_site_tables_left', COUNT(*)
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('site', 'site_change_log', 'site_usage')
UNION ALL
SELECT 'coordinates_left', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_site'
    AND COLUMN_NAME IN ('longitude', 'latitude')
UNION ALL
SELECT 'site_change_log_triggers', COUNT(*)
  FROM information_schema.TRIGGERS
  WHERE TRIGGER_SCHEMA = DATABASE() AND EVENT_OBJECT_TABLE = 'gad_site_change_log'
UNION ALL
SELECT 'gad_site_rows', COUNT(*) FROM gad_site
UNION ALL
SELECT 'gad_site_usage_rows', COUNT(*) FROM gad_site_usage
UNION ALL
SELECT 'gad_site_change_log_rows', COUNT(*) FROM gad_site_change_log;
