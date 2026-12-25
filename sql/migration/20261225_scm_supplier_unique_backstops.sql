-- 20261225_scm_supplier_unique_backstops.sql
-- R10-D P2-1：为 SCM 供应商域三处并发防重补 DB 唯一兜底（不改已登记的基础建表脚本 sha）
--   1) scm_supplier_qualification_scope（R10-3/R3-2）：
--      新增仅对 ACTIVE 行生效的生成列唯一键 uk_qualification_scope_active，
--      可空维度统一以 '*' 哨兵编码，避免 ALL 等空维度组合被 MySQL NULL 语义放行；
--      同时移除旧 uk_qualification_scope，否则软停用旧 INACTIVE 行后同键新 ACTIVE 行仍会撞旧键。
--   2) scm_supplier_supply_qualification_apply（R3-3）：
--      新增业务唯一键 uk_supply_apply_new_scope：仅 NEW 且未被驳回/取消
--      （apply_status NOT IN ('REJECTED','CANCELLED')）的申请占用
--      (supplier_material_id, source_id, source_site_id)，与 countOpenByBusinessScope 口径对齐；
--      被驳回或取消后释放，可重新申请。
--   3) scm_supplier_source（R3-4）：
--      新增 uk_source_registration_no_hash(registration_no_hash)，NULL 不参与唯一性。
-- 执行前只读预检（必须在目标库先跑，有重复需先业务清理，否则加唯一键会失败）：
--   SELECT qualification_id, scope_type, material_category_id, material_id,
--          business_scope_code, source_site_id, COUNT(*) AS cnt
--     FROM scm_supplier_qualification_scope WHERE scope_status = 'ACTIVE'
--    GROUP BY qualification_id, scope_type, material_category_id, material_id,
--             business_scope_code, source_site_id HAVING COUNT(*) > 1;
--   SELECT supplier_material_id, source_id, source_site_id, COUNT(*) AS cnt
--     FROM scm_supplier_supply_qualification_apply
--    WHERE apply_type = 'NEW' AND apply_status NOT IN ('REJECTED','CANCELLED')
--    GROUP BY supplier_material_id, source_id, source_site_id HAVING COUNT(*) > 1;
--   SELECT registration_no_hash, COUNT(*) AS cnt
--     FROM scm_supplier_source WHERE registration_no_hash IS NOT NULL
--    GROUP BY registration_no_hash HAVING COUNT(*) > 1;
-- 幂等：全部 DDL 经 information_schema 判定后动态执行，可重复执行；生成列会重建表，需维护窗口。
-- 回滚（确认无业务影响时）：
--   ALTER TABLE scm_supplier_qualification_scope DROP INDEX uk_qualification_scope_active,
--     DROP COLUMN active_scope_key;
--   ALTER TABLE scm_supplier_qualification_scope ADD UNIQUE KEY uk_qualification_scope
--     (qualification_id, scope_type, material_category_id, material_id, business_scope_code, source_site_id);
--   ALTER TABLE scm_supplier_supply_qualification_apply DROP INDEX uk_supply_apply_new_scope,
--     DROP COLUMN active_new_scope_key;
--   ALTER TABLE scm_supplier_source DROP INDEX uk_source_registration_no_hash;
SET NAMES utf8mb4;

-- ============ 1. scm_supplier_qualification_scope：ACTIVE 行范围唯一 ============

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'scm_supplier_qualification_scope'
    AND COLUMN_NAME = 'active_scope_key'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `scm_supplier_qualification_scope` ADD COLUMN `active_scope_key` VARCHAR(200) GENERATED ALWAYS AS (CASE WHEN `scope_status` = ''ACTIVE'' THEN CONCAT_WS(''|'', `qualification_id`, `scope_type`, IFNULL(CAST(`material_category_id` AS CHAR), ''*''), IFNULL(CAST(`material_id` AS CHAR), ''*''), IFNULL(`business_scope_code`, ''*''), IFNULL(CAST(`source_site_id` AS CHAR), ''*'')) ELSE NULL END) STORED COMMENT ''生效范围唯一守卫（仅 ACTIVE 行有值，空维度用 * 哨兵）''',
  'SELECT ''scm_supplier_qualification_scope.active_scope_key exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'scm_supplier_qualification_scope'
    AND INDEX_NAME = 'uk_qualification_scope_active'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `scm_supplier_qualification_scope` ADD UNIQUE INDEX `uk_qualification_scope_active` (`active_scope_key`)',
  'SELECT ''scm_supplier_qualification_scope.uk_qualification_scope_active exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'scm_supplier_qualification_scope'
    AND INDEX_NAME = 'uk_qualification_scope'
);
SET @ddl := IF(
  @idx_exists > 0,
  'ALTER TABLE `scm_supplier_qualification_scope` DROP INDEX `uk_qualification_scope`',
  'SELECT ''scm_supplier_qualification_scope.uk_qualification_scope absent'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 2. scm_supplier_supply_qualification_apply：NEW 活跃申请业务唯一 ============

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'scm_supplier_supply_qualification_apply'
    AND COLUMN_NAME = 'active_new_scope_key'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `scm_supplier_supply_qualification_apply` ADD COLUMN `active_new_scope_key` VARCHAR(128) GENERATED ALWAYS AS (CASE WHEN `apply_type` = ''NEW'' AND `apply_status` NOT IN (''REJECTED'', ''CANCELLED'') THEN CONCAT_WS(''|'', `supplier_material_id`, `source_id`, `source_site_id`) ELSE NULL END) STORED COMMENT ''NEW活跃申请业务范围唯一守卫（驳回/取消后释放）''',
  'SELECT ''scm_supplier_supply_qualification_apply.active_new_scope_key exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'scm_supplier_supply_qualification_apply'
    AND INDEX_NAME = 'uk_supply_apply_new_scope'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `scm_supplier_supply_qualification_apply` ADD UNIQUE INDEX `uk_supply_apply_new_scope` (`active_new_scope_key`)',
  'SELECT ''scm_supplier_supply_qualification_apply.uk_supply_apply_new_scope exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 3. scm_supplier_source：注册编号摘要唯一 ============

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'scm_supplier_source'
    AND INDEX_NAME = 'uk_source_registration_no_hash'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `scm_supplier_source` ADD UNIQUE INDEX `uk_source_registration_no_hash` (`registration_no_hash`)',
  'SELECT ''scm_supplier_source.uk_source_registration_no_hash exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 自校验（只读，执行后跑） ============
-- SELECT table_name, index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
--   FROM information_schema.statistics
--  WHERE table_schema = DATABASE()
--    AND table_name IN ('scm_supplier_qualification_scope',
--                       'scm_supplier_supply_qualification_apply',
--                       'scm_supplier_source')
--  GROUP BY table_name, index_name, non_unique
--  ORDER BY table_name, index_name;
