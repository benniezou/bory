-- 20261216_qms_patrol_cleanup.sql
-- 背景：生产定时巡检归属 MES（prod_insp_plan / prod_insp_task / ProdInspScheduleTask，
--   菜单 3400 巡检计划 + 3401 巡检任务，sys_job 每分钟自动排程）。
--   QMS 侧重复的巡检规则/排程实现已删除：
--   QmPatrolRule / QmPatrolSchedule / QmPatrolRuleMapper / QmPatrolScheduleMapper /
--   IPatrolSchedulerService / PatrolSchedulerServiceImpl / QmsPatrolController
--   及前端 api/qms/patrol.ts、views/qms/standard/patrol/index.vue。
-- 本脚本清理数据库内残留：菜单与角色授权、字典、编码规则、qm_inspection_task.patrol_schedule_id 列；
--   旧巡检表 md_equipment_patrol_rule / md_equipment_patrol_schedule 的处置见第 5 段（默认不自动执行）。
-- 执行前：
--   1) 备份 aerps（deploy/scripts/backup.sh）；
--   2) 确认包含本次清理的构建已部署（/qms/patrol/** 端点已下线，前端 patrol 页已移除）。
-- 幂等：DELETE 可重复执行；DDL 先查 information_schema 再动态执行。
-- 回滚：菜单/字典/编码规则以备份恢复；patrol_schedule_id 列可按备份列定义重新添加。
SET NAMES utf8mb4;

-- ============ 1. 菜单与角色授权 ============
-- 覆盖菜单 3978「巡检规则」及按钮 4034-4037（按 perms/component 匹配，不依赖固定 menu_id）
DELETE rm FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.perms LIKE 'qms:patrol:%'
   OR m.component = 'qms/standard/patrol/index';

DELETE FROM sys_menu
WHERE perms LIKE 'qms:patrol:%'
   OR component = 'qms/standard/patrol/index';

-- ============ 2. 字典 ============
DELETE FROM sys_dict_data WHERE dict_type IN ('qms_patrol_anchor', 'qms_patrol_status');
DELETE FROM sys_dict_type WHERE dict_type IN ('qms_patrol_anchor', 'qms_patrol_status');

-- qms_source_type 的 PATROL「巡检排程」项：仅当历史任务无 source_type='PATROL' 时删除
DELETE d FROM sys_dict_data d
WHERE d.dict_type = 'qms_source_type'
  AND d.dict_value = 'PATROL'
  AND NOT EXISTS (SELECT 1 FROM qm_inspection_task t WHERE t.source_type = 'PATROL');

-- ============ 3. 编码规则 ============
DELETE FROM sys_code_sequence WHERE rule_code = 'QMS_PATROL';
DELETE FROM sys_code_rule WHERE rule_code = 'QMS_PATROL';

DELETE s FROM sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'QMS_PATROL';
DELETE FROM sys_number_rule WHERE rule_code = 'QMS_PATROL';

-- ============ 4. qm_inspection_task.patrol_schedule_id 列与索引 ============
SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'qm_inspection_task' AND index_name = 'idx_qm_task_patrol');
SET @ddl := IF(@idx_exists > 0,
  'ALTER TABLE `qm_inspection_task` DROP INDEX `idx_qm_task_patrol`',
  'SELECT ''idx_qm_task_patrol not exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'qm_inspection_task' AND column_name = 'patrol_schedule_id');
SET @ddl := IF(@col_exists > 0,
  'ALTER TABLE `qm_inspection_task` DROP COLUMN `patrol_schedule_id`',
  'SELECT ''patrol_schedule_id not exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 5. 旧巡检表 md_equipment_patrol_rule / md_equipment_patrol_schedule ============
-- 说明：两表已无代码引用（md 设备模块已移除），仅余 QMS 巡检冒烟数据
--   （2026-12-11 备份：rule 1 行 RULE-SMOKE-01，schedule 12 行）。
-- 默认保留不删；如需清理，人工确认已归档后手工执行以下两步：
-- 步骤 1（重命名归档，立即撤销线上可见表）：
--   RENAME TABLE md_equipment_patrol_rule TO zz_archive_equipment_patrol_rule_20261216,
--                md_equipment_patrol_schedule TO zz_archive_equipment_patrol_schedule_20261216;
-- 步骤 2（观察期 >= 1 个发布周期确认无引用后再删）：
--   DROP TABLE zz_archive_equipment_patrol_rule_20261216;
--   DROP TABLE zz_archive_equipment_patrol_schedule_20261216;

-- ============ 6. 后置校验（只读） ============
-- 预期：menu_left=0、patrol_dict_left=0、patrol_code_rule_left=0、patrol_column_left=0、mes_insp_menu_exists=2
SELECT 'menu_left' AS chk, COUNT(*) AS cnt FROM sys_menu
  WHERE perms LIKE 'qms:patrol:%' OR component = 'qms/standard/patrol/index'
UNION ALL
SELECT 'patrol_dict_left', COUNT(*) FROM sys_dict_type
  WHERE dict_type IN ('qms_patrol_anchor', 'qms_patrol_status')
UNION ALL
SELECT 'patrol_code_rule_left', COUNT(*) FROM sys_code_rule WHERE rule_code = 'QMS_PATROL'
UNION ALL
SELECT 'patrol_column_left', COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'qm_inspection_task' AND column_name = 'patrol_schedule_id'
UNION ALL
SELECT 'mes_insp_menu_exists', COUNT(*) FROM sys_menu
  WHERE perms IN ('production:inspPlan:list', 'production:inspTask:list');
