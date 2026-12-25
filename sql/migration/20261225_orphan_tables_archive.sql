-- ============================================================================
-- 20261225_orphan_tables_archive.sql
-- 阶段一：42 张历史遗留无引用表归档（重命名为 zz_archive_<原名>_20261225）
--   背景：2026-12-25 对 aerps 890 张基表做 src/main 去注释、大小写敏感表名扫描，
--     并核查动态表配置/视图/触发器/外键，58 张零引用表中排除 11 张 QRTZ_*、
--     4 张备份快照表、1 张运维账本 sys_schema_migration 后，确认以下 42 张为
--     历史遗留业务孤儿表（精确 COUNT(*) 共 576,756 行）。
--   范围：仅归档本脚本列出的 42 张表；不动 QRTZ_*、备份表、sys_schema_migration。
--   执行库：aerps（正式库 DDL；执行前备份、获用户授权；执行后登记）
--   执行前：
--     1) 备份 aerps：deploy/scripts/backup.sh
--     2) 确认旧 CNERP/MES/外围系统已停止写入这 42 张表
--        （本仓库代码/视图/触发器/入向外键均无引用，但库内无法证明外部系统不写入）
--   登记：
--     ./deploy/scripts/register-migration.sh sql/migration/20261225_orphan_tables_archive.sql "42张历史孤儿表归档"
--   幂等：源表存在 -> RENAME；源表不存在且归档表存在 -> SKIP；两者都不存在 -> SKIP；
--     源表与归档表同时存在时 RENAME 会因目标表已存在报错，需人工核对。
--   回滚：见文末注释的反向 RENAME 语句（须在阶段二物理删除前执行）。
--   物理清理：本脚本不 DROP；观察 >= 1 个发布周期确认无引用后，再执行
--     20261225_orphan_tables_archive_drop.sql。
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 0. 执行前只读核查 ============
-- 期望：source_tables_found=42、archive_tables_found=0、
--      inbound_foreign_keys=0、dependent_views=0、source_triggers=0；
-- 任一不符先停下人工核对。
SELECT COUNT(*) AS source_tables_found
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_TYPE = 'BASE TABLE'
  AND TABLE_NAME IN (
  'cnerp_borrow_opening', 'cnerp_stock_opening', 'cnerp_stock_opening_area',
  'dispatch_version', 'eam_equipment', 'material_cost',
  'material_quality', 'material_unit_conv', 'md_equipment_migration_map',
  'md_equipment_patrol_rule', 'md_equipment_patrol_schedule', 'mes_dispatch_order',
  'mes_dispatch_order_item', 'mes_dispatch_team', 'mes_dispatch_worker',
  'mes_downtime_record', 'mes_exception_action', 'mes_material_consumption',
  'mes_mold_component', 'mes_mold_production', 'mes_mold_trial',
  'mes_mold_trial_issue', 'mes_operation', 'mes_operation_attendance',
  'mes_operation_dependency', 'mes_operation_execution', 'mes_operation_execution_log',
  'mes_operation_parameter', 'mes_operation_parameter_record', 'mes_operation_task',
  'mes_operation_transfer', 'mes_production_exception', 'mes_routing',
  'mes_routing_version', 'mes_trace_material', 'mes_trace_output',
  'mes_trace_relation', 'mes_work_order_operation', 'mold_maintenance_order',
  'mold_maintenance_plan', 'mold_repair_order', 'supplier_material'
  );

SELECT COUNT(*) AS archive_tables_found
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME REGEXP '^zz_archive_.*_20261225$';

SELECT COUNT(*) AS inbound_foreign_keys
FROM information_schema.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = DATABASE()
  AND REFERENCED_TABLE_SCHEMA = DATABASE()
  AND REFERENCED_TABLE_NAME IN (
  'cnerp_borrow_opening', 'cnerp_stock_opening', 'cnerp_stock_opening_area',
  'dispatch_version', 'eam_equipment', 'material_cost',
  'material_quality', 'material_unit_conv', 'md_equipment_migration_map',
  'md_equipment_patrol_rule', 'md_equipment_patrol_schedule', 'mes_dispatch_order',
  'mes_dispatch_order_item', 'mes_dispatch_team', 'mes_dispatch_worker',
  'mes_downtime_record', 'mes_exception_action', 'mes_material_consumption',
  'mes_mold_component', 'mes_mold_production', 'mes_mold_trial',
  'mes_mold_trial_issue', 'mes_operation', 'mes_operation_attendance',
  'mes_operation_dependency', 'mes_operation_execution', 'mes_operation_execution_log',
  'mes_operation_parameter', 'mes_operation_parameter_record', 'mes_operation_task',
  'mes_operation_transfer', 'mes_production_exception', 'mes_routing',
  'mes_routing_version', 'mes_trace_material', 'mes_trace_output',
  'mes_trace_relation', 'mes_work_order_operation', 'mold_maintenance_order',
  'mold_maintenance_plan', 'mold_repair_order', 'supplier_material'
  );

SELECT COUNT(*) AS dependent_views
FROM information_schema.VIEW_TABLE_USAGE
WHERE VIEW_SCHEMA = DATABASE()
  AND TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
  'cnerp_borrow_opening', 'cnerp_stock_opening', 'cnerp_stock_opening_area',
  'dispatch_version', 'eam_equipment', 'material_cost',
  'material_quality', 'material_unit_conv', 'md_equipment_migration_map',
  'md_equipment_patrol_rule', 'md_equipment_patrol_schedule', 'mes_dispatch_order',
  'mes_dispatch_order_item', 'mes_dispatch_team', 'mes_dispatch_worker',
  'mes_downtime_record', 'mes_exception_action', 'mes_material_consumption',
  'mes_mold_component', 'mes_mold_production', 'mes_mold_trial',
  'mes_mold_trial_issue', 'mes_operation', 'mes_operation_attendance',
  'mes_operation_dependency', 'mes_operation_execution', 'mes_operation_execution_log',
  'mes_operation_parameter', 'mes_operation_parameter_record', 'mes_operation_task',
  'mes_operation_transfer', 'mes_production_exception', 'mes_routing',
  'mes_routing_version', 'mes_trace_material', 'mes_trace_output',
  'mes_trace_relation', 'mes_work_order_operation', 'mold_maintenance_order',
  'mold_maintenance_plan', 'mold_repair_order', 'supplier_material'
  );

SELECT COUNT(*) AS source_triggers
FROM information_schema.TRIGGERS
WHERE TRIGGER_SCHEMA = DATABASE()
  AND EVENT_OBJECT_TABLE IN (
  'cnerp_borrow_opening', 'cnerp_stock_opening', 'cnerp_stock_opening_area',
  'dispatch_version', 'eam_equipment', 'material_cost',
  'material_quality', 'material_unit_conv', 'md_equipment_migration_map',
  'md_equipment_patrol_rule', 'md_equipment_patrol_schedule', 'mes_dispatch_order',
  'mes_dispatch_order_item', 'mes_dispatch_team', 'mes_dispatch_worker',
  'mes_downtime_record', 'mes_exception_action', 'mes_material_consumption',
  'mes_mold_component', 'mes_mold_production', 'mes_mold_trial',
  'mes_mold_trial_issue', 'mes_operation', 'mes_operation_attendance',
  'mes_operation_dependency', 'mes_operation_execution', 'mes_operation_execution_log',
  'mes_operation_parameter', 'mes_operation_parameter_record', 'mes_operation_task',
  'mes_operation_transfer', 'mes_production_exception', 'mes_routing',
  'mes_routing_version', 'mes_trace_material', 'mes_trace_output',
  'mes_trace_relation', 'mes_work_order_operation', 'mold_maintenance_order',
  'mold_maintenance_plan', 'mold_repair_order', 'supplier_material'
  );

-- ============ 1. 逐表归档（RENAME，保留数据与表结构） ============
-- ---------- 01/42 cnerp_borrow_opening（86,352 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cnerp_borrow_opening');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_cnerp_borrow_opening_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `cnerp_borrow_opening` TO `zz_archive_cnerp_borrow_opening_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP cnerp_borrow_opening: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP cnerp_borrow_opening: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 02/42 cnerp_stock_opening（244,106 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cnerp_stock_opening');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_cnerp_stock_opening_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `cnerp_stock_opening` TO `zz_archive_cnerp_stock_opening_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP cnerp_stock_opening: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP cnerp_stock_opening: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 03/42 cnerp_stock_opening_area（236,521 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'cnerp_stock_opening_area');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_cnerp_stock_opening_area_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `cnerp_stock_opening_area` TO `zz_archive_cnerp_stock_opening_area_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP cnerp_stock_opening_area: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP cnerp_stock_opening_area: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 04/42 dispatch_version（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_version');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_dispatch_version_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `dispatch_version` TO `zz_archive_dispatch_version_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP dispatch_version: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP dispatch_version: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 05/42 eam_equipment（1,041 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'eam_equipment');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_eam_equipment_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `eam_equipment` TO `zz_archive_eam_equipment_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP eam_equipment: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP eam_equipment: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 06/42 material_cost（7,446 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_cost');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_material_cost_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `material_cost` TO `zz_archive_material_cost_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP material_cost: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP material_cost: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 07/42 material_quality（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_quality');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_material_quality_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `material_quality` TO `zz_archive_material_quality_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP material_quality: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP material_quality: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 08/42 material_unit_conv（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'material_unit_conv');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_material_unit_conv_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `material_unit_conv` TO `zz_archive_material_unit_conv_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP material_unit_conv: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP material_unit_conv: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 09/42 md_equipment_migration_map（1,041 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_migration_map');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_migration_map_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_migration_map` TO `zz_archive_md_equipment_migration_map_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_migration_map: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_migration_map: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 10/42 md_equipment_patrol_rule（1 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_patrol_rule');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_patrol_rule_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_patrol_rule` TO `zz_archive_md_equipment_patrol_rule_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_patrol_rule: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_patrol_rule: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 11/42 md_equipment_patrol_schedule（12 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_patrol_schedule');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_md_equipment_patrol_schedule_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `md_equipment_patrol_schedule` TO `zz_archive_md_equipment_patrol_schedule_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP md_equipment_patrol_schedule: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP md_equipment_patrol_schedule: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 12/42 mes_dispatch_order（19 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_dispatch_order');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_dispatch_order_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_dispatch_order` TO `zz_archive_mes_dispatch_order_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_dispatch_order: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_dispatch_order: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 13/42 mes_dispatch_order_item（19 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_dispatch_order_item');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_dispatch_order_item_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_dispatch_order_item` TO `zz_archive_mes_dispatch_order_item_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_dispatch_order_item: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_dispatch_order_item: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 14/42 mes_dispatch_team（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_dispatch_team');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_dispatch_team_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_dispatch_team` TO `zz_archive_mes_dispatch_team_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_dispatch_team: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_dispatch_team: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 15/42 mes_dispatch_worker（18 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_dispatch_worker');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_dispatch_worker_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_dispatch_worker` TO `zz_archive_mes_dispatch_worker_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_dispatch_worker: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_dispatch_worker: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 16/42 mes_downtime_record（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_downtime_record');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_downtime_record_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_downtime_record` TO `zz_archive_mes_downtime_record_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_downtime_record: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_downtime_record: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 17/42 mes_exception_action（2 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_exception_action');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_exception_action_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_exception_action` TO `zz_archive_mes_exception_action_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_exception_action: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_exception_action: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 18/42 mes_material_consumption（3 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_material_consumption');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_material_consumption_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_material_consumption` TO `zz_archive_mes_material_consumption_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_material_consumption: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_material_consumption: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 19/42 mes_mold_component（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_mold_component');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_mold_component_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_mold_component` TO `zz_archive_mes_mold_component_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_mold_component: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_mold_component: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 20/42 mes_mold_production（2 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_mold_production');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_mold_production_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_mold_production` TO `zz_archive_mes_mold_production_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_mold_production: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_mold_production: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 21/42 mes_mold_trial（2 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_mold_trial');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_mold_trial_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_mold_trial` TO `zz_archive_mes_mold_trial_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_mold_trial: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_mold_trial: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 22/42 mes_mold_trial_issue（1 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_mold_trial_issue');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_mold_trial_issue_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_mold_trial_issue` TO `zz_archive_mes_mold_trial_issue_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_mold_trial_issue: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_mold_trial_issue: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 23/42 mes_operation（14 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation` TO `zz_archive_mes_operation_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 24/42 mes_operation_attendance（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_attendance');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_attendance_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_attendance` TO `zz_archive_mes_operation_attendance_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_attendance: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_attendance: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 25/42 mes_operation_dependency（14 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_dependency');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_dependency_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_dependency` TO `zz_archive_mes_operation_dependency_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_dependency: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_dependency: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 26/42 mes_operation_execution（13 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_execution');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_execution_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_execution` TO `zz_archive_mes_operation_execution_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_execution: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_execution: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 27/42 mes_operation_execution_log（32 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_execution_log');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_execution_log_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_execution_log` TO `zz_archive_mes_operation_execution_log_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_execution_log: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_execution_log: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 28/42 mes_operation_parameter（4 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_parameter');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_parameter_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_parameter` TO `zz_archive_mes_operation_parameter_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_parameter: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_parameter: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 29/42 mes_operation_parameter_record（3 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_parameter_record');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_parameter_record_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_parameter_record` TO `zz_archive_mes_operation_parameter_record_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_parameter_record: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_parameter_record: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 30/42 mes_operation_task（26 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_task');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_task_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_task` TO `zz_archive_mes_operation_task_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_task: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_task: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 31/42 mes_operation_transfer（5 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_operation_transfer');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_operation_transfer_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_operation_transfer` TO `zz_archive_mes_operation_transfer_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_operation_transfer: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_operation_transfer: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 32/42 mes_production_exception（2 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_production_exception');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_production_exception_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_production_exception` TO `zz_archive_mes_production_exception_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_production_exception: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_production_exception: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 33/42 mes_routing（10 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_routing');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_routing_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_routing` TO `zz_archive_mes_routing_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_routing: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_routing: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 34/42 mes_routing_version（10 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_routing_version');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_routing_version_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_routing_version` TO `zz_archive_mes_routing_version_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_routing_version: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_routing_version: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 35/42 mes_trace_material（5 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_trace_material');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_trace_material_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_trace_material` TO `zz_archive_mes_trace_material_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_trace_material: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_trace_material: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 36/42 mes_trace_output（5 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_trace_output');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_trace_output_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_trace_output` TO `zz_archive_mes_trace_output_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_trace_output: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_trace_output: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 37/42 mes_trace_relation（5 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_trace_relation');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_trace_relation_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_trace_relation` TO `zz_archive_mes_trace_relation_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_trace_relation: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_trace_relation: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 38/42 mes_work_order_operation（22 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mes_work_order_operation');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mes_work_order_operation_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mes_work_order_operation` TO `zz_archive_mes_work_order_operation_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mes_work_order_operation: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mes_work_order_operation: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 39/42 mold_maintenance_order（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mold_maintenance_order');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mold_maintenance_order_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mold_maintenance_order` TO `zz_archive_mold_maintenance_order_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mold_maintenance_order: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mold_maintenance_order: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 40/42 mold_maintenance_plan（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mold_maintenance_plan');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mold_maintenance_plan_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mold_maintenance_plan` TO `zz_archive_mold_maintenance_plan_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mold_maintenance_plan: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mold_maintenance_plan: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 41/42 mold_repair_order（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'mold_repair_order');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_mold_repair_order_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `mold_repair_order` TO `zz_archive_mold_repair_order_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP mold_repair_order: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP mold_repair_order: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ---------- 42/42 supplier_material（0 行） ----------
SET @src_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'supplier_material');
SET @dst_exists := (SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'zz_archive_supplier_material_20261225');
SET @ddl := CASE
  WHEN @src_exists = 1 THEN 'RENAME TABLE `supplier_material` TO `zz_archive_supplier_material_20261225`'
  WHEN @dst_exists = 1 THEN 'SELECT ''SKIP supplier_material: already archived'' AS archive_status'
  ELSE 'SELECT ''SKIP supplier_material: source absent'' AS archive_status'
END;
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 2. 执行后自校验（只读） ============
-- 期望：remaining_sources=0、archived_sources=42
SELECT COUNT(*) AS remaining_sources
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
  'cnerp_borrow_opening', 'cnerp_stock_opening', 'cnerp_stock_opening_area',
  'dispatch_version', 'eam_equipment', 'material_cost',
  'material_quality', 'material_unit_conv', 'md_equipment_migration_map',
  'md_equipment_patrol_rule', 'md_equipment_patrol_schedule', 'mes_dispatch_order',
  'mes_dispatch_order_item', 'mes_dispatch_team', 'mes_dispatch_worker',
  'mes_downtime_record', 'mes_exception_action', 'mes_material_consumption',
  'mes_mold_component', 'mes_mold_production', 'mes_mold_trial',
  'mes_mold_trial_issue', 'mes_operation', 'mes_operation_attendance',
  'mes_operation_dependency', 'mes_operation_execution', 'mes_operation_execution_log',
  'mes_operation_parameter', 'mes_operation_parameter_record', 'mes_operation_task',
  'mes_operation_transfer', 'mes_production_exception', 'mes_routing',
  'mes_routing_version', 'mes_trace_material', 'mes_trace_output',
  'mes_trace_relation', 'mes_work_order_operation', 'mold_maintenance_order',
  'mold_maintenance_plan', 'mold_repair_order', 'supplier_material'
  );

SELECT COUNT(*) AS archived_sources
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME REGEXP '^zz_archive_.*_20261225$';

-- ============ 回滚（默认注释；仅阶段一归档后、阶段二清理前可用） ============
-- 若仅部分表已归档，请按实际存在的归档表裁剪下面的 RENAME 语句。
-- RENAME TABLE
--   `zz_archive_cnerp_borrow_opening_20261225` TO `cnerp_borrow_opening`,
--   `zz_archive_cnerp_stock_opening_20261225` TO `cnerp_stock_opening`,
--   `zz_archive_cnerp_stock_opening_area_20261225` TO `cnerp_stock_opening_area`,
--   `zz_archive_dispatch_version_20261225` TO `dispatch_version`,
--   `zz_archive_eam_equipment_20261225` TO `eam_equipment`,
--   `zz_archive_material_cost_20261225` TO `material_cost`,
--   `zz_archive_material_quality_20261225` TO `material_quality`,
--   `zz_archive_material_unit_conv_20261225` TO `material_unit_conv`,
--   `zz_archive_md_equipment_migration_map_20261225` TO `md_equipment_migration_map`,
--   `zz_archive_md_equipment_patrol_rule_20261225` TO `md_equipment_patrol_rule`,
--   `zz_archive_md_equipment_patrol_schedule_20261225` TO `md_equipment_patrol_schedule`,
--   `zz_archive_mes_dispatch_order_20261225` TO `mes_dispatch_order`,
--   `zz_archive_mes_dispatch_order_item_20261225` TO `mes_dispatch_order_item`,
--   `zz_archive_mes_dispatch_team_20261225` TO `mes_dispatch_team`,
--   `zz_archive_mes_dispatch_worker_20261225` TO `mes_dispatch_worker`,
--   `zz_archive_mes_downtime_record_20261225` TO `mes_downtime_record`,
--   `zz_archive_mes_exception_action_20261225` TO `mes_exception_action`,
--   `zz_archive_mes_material_consumption_20261225` TO `mes_material_consumption`,
--   `zz_archive_mes_mold_component_20261225` TO `mes_mold_component`,
--   `zz_archive_mes_mold_production_20261225` TO `mes_mold_production`,
--   `zz_archive_mes_mold_trial_20261225` TO `mes_mold_trial`,
--   `zz_archive_mes_mold_trial_issue_20261225` TO `mes_mold_trial_issue`,
--   `zz_archive_mes_operation_20261225` TO `mes_operation`,
--   `zz_archive_mes_operation_attendance_20261225` TO `mes_operation_attendance`,
--   `zz_archive_mes_operation_dependency_20261225` TO `mes_operation_dependency`,
--   `zz_archive_mes_operation_execution_20261225` TO `mes_operation_execution`,
--   `zz_archive_mes_operation_execution_log_20261225` TO `mes_operation_execution_log`,
--   `zz_archive_mes_operation_parameter_20261225` TO `mes_operation_parameter`,
--   `zz_archive_mes_operation_parameter_record_20261225` TO `mes_operation_parameter_record`,
--   `zz_archive_mes_operation_task_20261225` TO `mes_operation_task`,
--   `zz_archive_mes_operation_transfer_20261225` TO `mes_operation_transfer`,
--   `zz_archive_mes_production_exception_20261225` TO `mes_production_exception`,
--   `zz_archive_mes_routing_20261225` TO `mes_routing`,
--   `zz_archive_mes_routing_version_20261225` TO `mes_routing_version`,
--   `zz_archive_mes_trace_material_20261225` TO `mes_trace_material`,
--   `zz_archive_mes_trace_output_20261225` TO `mes_trace_output`,
--   `zz_archive_mes_trace_relation_20261225` TO `mes_trace_relation`,
--   `zz_archive_mes_work_order_operation_20261225` TO `mes_work_order_operation`,
--   `zz_archive_mold_maintenance_order_20261225` TO `mold_maintenance_order`,
--   `zz_archive_mold_maintenance_plan_20261225` TO `mold_maintenance_plan`,
--   `zz_archive_mold_repair_order_20261225` TO `mold_repair_order`,
--   `zz_archive_supplier_material_20261225` TO `supplier_material`;
