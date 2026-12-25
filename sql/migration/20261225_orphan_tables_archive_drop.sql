-- ============================================================================
-- 20261225_orphan_tables_archive_drop.sql
-- 阶段二：物理删除已归档的 42 张历史遗留孤儿表
--   前置：
--     1) 已执行并登记 20261225_orphan_tables_archive.sql；
--     2) 归档表 zz_archive_*_20261225 已观察 >= 1 个发布周期；
--     3) 确认旧外部系统、报表/审计脚本均不再依赖这些表；
--     4) 已完成 aerps 全量备份（deploy/scripts/backup.sh）。
--   执行库：aerps（正式库 DDL；执行前备份、获用户授权；执行后登记）
--   登记：
--     ./deploy/scripts/register-migration.sh sql/migration/20261225_orphan_tables_archive_drop.sql "42张孤立归档表物理清理"
--   安全：只删除 zz_archive_<原名>_20261225，不触碰原表名；DROP TABLE IF EXISTS 幂等。
--   回滚：不可逆；只能依赖归档前/删除前备份恢复。
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 0. 执行前只读核查 ============
-- 期望：archived_tables_found=42、source_tables_found=0；
-- 任一不符先停下人工核对，避免误删。
SELECT COUNT(*) AS archived_tables_found
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_TYPE = 'BASE TABLE'
  AND TABLE_NAME REGEXP '^zz_archive_.*_20261225$';

SELECT COUNT(*) AS source_tables_found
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

-- ============ 1. 删除归档表 ============
-- 01/42 cnerp_borrow_opening（归档表 86,352 行）
DROP TABLE IF EXISTS `zz_archive_cnerp_borrow_opening_20261225`;
-- 02/42 cnerp_stock_opening（归档表 244,106 行）
DROP TABLE IF EXISTS `zz_archive_cnerp_stock_opening_20261225`;
-- 03/42 cnerp_stock_opening_area（归档表 236,521 行）
DROP TABLE IF EXISTS `zz_archive_cnerp_stock_opening_area_20261225`;
-- 04/42 dispatch_version（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_dispatch_version_20261225`;
-- 05/42 eam_equipment（归档表 1,041 行）
DROP TABLE IF EXISTS `zz_archive_eam_equipment_20261225`;
-- 06/42 material_cost（归档表 7,446 行）
DROP TABLE IF EXISTS `zz_archive_material_cost_20261225`;
-- 07/42 material_quality（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_material_quality_20261225`;
-- 08/42 material_unit_conv（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_material_unit_conv_20261225`;
-- 09/42 md_equipment_migration_map（归档表 1,041 行）
DROP TABLE IF EXISTS `zz_archive_md_equipment_migration_map_20261225`;
-- 10/42 md_equipment_patrol_rule（归档表 1 行）
DROP TABLE IF EXISTS `zz_archive_md_equipment_patrol_rule_20261225`;
-- 11/42 md_equipment_patrol_schedule（归档表 12 行）
DROP TABLE IF EXISTS `zz_archive_md_equipment_patrol_schedule_20261225`;
-- 12/42 mes_dispatch_order（归档表 19 行）
DROP TABLE IF EXISTS `zz_archive_mes_dispatch_order_20261225`;
-- 13/42 mes_dispatch_order_item（归档表 19 行）
DROP TABLE IF EXISTS `zz_archive_mes_dispatch_order_item_20261225`;
-- 14/42 mes_dispatch_team（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mes_dispatch_team_20261225`;
-- 15/42 mes_dispatch_worker（归档表 18 行）
DROP TABLE IF EXISTS `zz_archive_mes_dispatch_worker_20261225`;
-- 16/42 mes_downtime_record（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mes_downtime_record_20261225`;
-- 17/42 mes_exception_action（归档表 2 行）
DROP TABLE IF EXISTS `zz_archive_mes_exception_action_20261225`;
-- 18/42 mes_material_consumption（归档表 3 行）
DROP TABLE IF EXISTS `zz_archive_mes_material_consumption_20261225`;
-- 19/42 mes_mold_component（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mes_mold_component_20261225`;
-- 20/42 mes_mold_production（归档表 2 行）
DROP TABLE IF EXISTS `zz_archive_mes_mold_production_20261225`;
-- 21/42 mes_mold_trial（归档表 2 行）
DROP TABLE IF EXISTS `zz_archive_mes_mold_trial_20261225`;
-- 22/42 mes_mold_trial_issue（归档表 1 行）
DROP TABLE IF EXISTS `zz_archive_mes_mold_trial_issue_20261225`;
-- 23/42 mes_operation（归档表 14 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_20261225`;
-- 24/42 mes_operation_attendance（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_attendance_20261225`;
-- 25/42 mes_operation_dependency（归档表 14 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_dependency_20261225`;
-- 26/42 mes_operation_execution（归档表 13 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_execution_20261225`;
-- 27/42 mes_operation_execution_log（归档表 32 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_execution_log_20261225`;
-- 28/42 mes_operation_parameter（归档表 4 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_parameter_20261225`;
-- 29/42 mes_operation_parameter_record（归档表 3 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_parameter_record_20261225`;
-- 30/42 mes_operation_task（归档表 26 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_task_20261225`;
-- 31/42 mes_operation_transfer（归档表 5 行）
DROP TABLE IF EXISTS `zz_archive_mes_operation_transfer_20261225`;
-- 32/42 mes_production_exception（归档表 2 行）
DROP TABLE IF EXISTS `zz_archive_mes_production_exception_20261225`;
-- 33/42 mes_routing（归档表 10 行）
DROP TABLE IF EXISTS `zz_archive_mes_routing_20261225`;
-- 34/42 mes_routing_version（归档表 10 行）
DROP TABLE IF EXISTS `zz_archive_mes_routing_version_20261225`;
-- 35/42 mes_trace_material（归档表 5 行）
DROP TABLE IF EXISTS `zz_archive_mes_trace_material_20261225`;
-- 36/42 mes_trace_output（归档表 5 行）
DROP TABLE IF EXISTS `zz_archive_mes_trace_output_20261225`;
-- 37/42 mes_trace_relation（归档表 5 行）
DROP TABLE IF EXISTS `zz_archive_mes_trace_relation_20261225`;
-- 38/42 mes_work_order_operation（归档表 22 行）
DROP TABLE IF EXISTS `zz_archive_mes_work_order_operation_20261225`;
-- 39/42 mold_maintenance_order（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mold_maintenance_order_20261225`;
-- 40/42 mold_maintenance_plan（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mold_maintenance_plan_20261225`;
-- 41/42 mold_repair_order（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_mold_repair_order_20261225`;
-- 42/42 supplier_material（归档表 0 行）
DROP TABLE IF EXISTS `zz_archive_supplier_material_20261225`;

-- ============ 2. 执行后自校验（只读） ============
-- 期望：archived_tables_left=0
SELECT COUNT(*) AS archived_tables_left
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME REGEXP '^zz_archive_.*_20261225$';
