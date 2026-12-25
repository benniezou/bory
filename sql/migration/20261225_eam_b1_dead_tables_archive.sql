-- ============================================================================
-- 20261225_eam_b1_dead_tables_archive.sql
-- EAM-B1 空壳清退·阶段一：4 张零行业务表归档（重命名为 zz_archive_<原名>_20261225）
--   背景：EAM-00-B 迁移矩阵判定旧点检/旧保养链 RETIRE；同批源码已删除
--     （AssetInspection* 链、EamMaintenanceTask 链，见 git 提交 EAM-B1）。
--   实况取证（2026-12-25 只读盘点）：4 张表 table_rows 均为 0；
--     md_equipment_inspection 的资产时间轴读侧已切 insp_task（EAM 域）。
--   不在本批：md_equipment_inspection_binding（AssetEquipmentInspectionBinding
--     实体仍在 asset_equipment_info 链引用，待 Q5 裁定）；
--     md_equipment_repair/_repair_part/_calibration_record（维修/校准 Q4 待裁）；
--     md_equipment_patrol_*（U3 归属待裁）。
--   执行库：aerps（正式库 DDL；执行前备份、获用户授权；执行后登记）
--   执行前：./deploy/scripts/backup.sh
--   登记：
--     ./deploy/scripts/register-migration.sh sql/migration/20261225_eam_b1_dead_tables_archive.sql "EAM-B1旧点检保养空表归档"
--   幂等：源表存在 -> RENAME；源表不存在且归档表存在 -> SKIP；两者都不存在 -> SKIP。
--   回滚：反向 RENAME（见文末注释），观察 >= 1 个发布周期后再物理删除。
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 0. 执行前只读核查 ============
-- 期望 source_tables_found=4、archive_tables_found=0、row_counts 全为 0；任一不符先停下人工核对。
SELECT COUNT(*) AS source_tables_found
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'
  AND TABLE_NAME IN ('md_equipment_inspection', 'md_equipment_inspection_item',
                     'md_equipment_inspection_template', 'md_equipment_maintenance_task');

SELECT COUNT(*) AS archive_tables_found
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('zz_archive_md_equipment_inspection_20261225',
                     'zz_archive_md_equipment_inspection_item_20261225',
                     'zz_archive_md_equipment_inspection_template_20261225',
                     'zz_archive_md_equipment_maintenance_task_20261225');

SELECT table_name, table_rows FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('md_equipment_inspection',
  'md_equipment_inspection_item', 'md_equipment_inspection_template', 'md_equipment_maintenance_task');

-- ============ 1. 逐表归档（RENAME，0 行，保留结构与回滚位） ============
-- ---------- 01/04 md_equipment_inspection（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_inspection_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_inspection` TO `zz_archive_md_equipment_inspection_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_inspection: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_inspection: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 02/04 md_equipment_inspection_item（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection_item');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_inspection_item_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_inspection_item` TO `zz_archive_md_equipment_inspection_item_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_inspection_item: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_inspection_item: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 03/04 md_equipment_inspection_template（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection_template');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_inspection_template_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_inspection_template` TO `zz_archive_md_equipment_inspection_template_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_inspection_template: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_inspection_template: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 04/04 md_equipment_maintenance_task（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_maintenance_task');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_maintenance_task_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_maintenance_task` TO `zz_archive_md_equipment_maintenance_task_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_maintenance_task: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_maintenance_task: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 2. 执行后核查 ============
-- 期望：remaining_source=0、archived=4
SELECT COUNT(*) AS remaining_source
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME IN ('md_equipment_inspection',
  'md_equipment_inspection_item', 'md_equipment_inspection_template', 'md_equipment_maintenance_task');
SELECT COUNT(*) AS archived
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('zz_archive_md_equipment_inspection_20261225',
                     'zz_archive_md_equipment_inspection_item_20261225',
                     'zz_archive_md_equipment_inspection_template_20261225',
                     'zz_archive_md_equipment_maintenance_task_20261225');

-- 回滚（观察期内执行）：
-- RENAME TABLE `zz_archive_md_equipment_inspection_20261225` TO `md_equipment_inspection`;
-- RENAME TABLE `zz_archive_md_equipment_inspection_item_20261225` TO `md_equipment_inspection_item`;
-- RENAME TABLE `zz_archive_md_equipment_inspection_template_20261225` TO `md_equipment_inspection_template`;
-- RENAME TABLE `zz_archive_md_equipment_maintenance_task_20261225` TO `md_equipment_maintenance_task`;
