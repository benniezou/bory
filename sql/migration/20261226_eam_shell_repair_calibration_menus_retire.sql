-- ============================================================================
-- 20261226_eam_shell_repair_calibration_menus_retire.sql
-- EAM-00-B Q4：清退维修/校准空壳菜单（3415 维修工单、3673 校准管理 及其按钮）
--   背景：EAM 审计 R9 判定三引擎并存是双写温床，对策为按域拆 insp 前先
--         RETIRE 空壳菜单（3671/3672 已随 EAM-B1 清退，本脚本处理余下的
--         3415/3673）。迁移矩阵 D 组：md_equipment_repair(+_part) 与
--         md_equipment_calibration_record 均 0 行，/eam/repair 与
--         /eam/calibration 为空转唯一实现，维修随 EAM-05 重做、校准归 EAM-06
--         同批迁移，本轮只收菜单与授权面，控制器/实体代码原位休眠不动。
--   前置：sys_menu 存在 13 行（3415,3434-3438,3450,3673,3700-3704）；
--         sys_role_menu 对应绑定 20 条（role 2 计 7 条、2199000000000000016 计 13 条）。
--         表 md_equipment_repair/md_equipment_repair_part/
--         md_equipment_calibration_record 不在孤儿归档清单内，本轮不归档不删除；
--         insp_rectification.linked_repair_order_id 重定向约束仅在"清退维修表"
--         前触发，本轮不涉及。
--   内容：仅删除上述 13 个 menu_id 的 sys_role_menu 绑定与 sys_menu 行。
--   影响：设备管理(3667)下维修/校准入口消失；资产档案页"报修"按钮
--         （v-hasPermi eam:repair:add）随授权清理自然隐藏，EAM-05 重做时恢复。
--   幂等：按主键 IN 删除，重复执行 0 行变更。
--   回滚：执行文末注释的 INSERT 原样恢复（快照取自 2026-12-26 09:10 现库）。
--   登记：./deploy/scripts/register-migration.sh \
--           sql/migration/20261226_eam_shell_repair_calibration_menus_retire.sql \
--           "Q4维修/校准空壳菜单清退"
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 0. 执行前只读核查 ============
-- 期望：menus_found=13、bindings_found=20；不符先停下人工核对。
SELECT COUNT(*) AS menus_found
FROM sys_menu
WHERE menu_id IN (3415,3434,3435,3436,3437,3438,3450,3673,3700,3701,3702,3703,3704);

SELECT COUNT(*) AS bindings_found
FROM sys_role_menu
WHERE menu_id IN (3415,3434,3435,3436,3437,3438,3450,3673,3700,3701,3702,3703,3704);

-- ============ 1. 解除角色授权 ============
DELETE FROM sys_role_menu
WHERE menu_id IN (3415,3434,3435,3436,3437,3438,3450,3673,3700,3701,3702,3703,3704);

-- ============ 2. 删除菜单行 ============
DELETE FROM sys_menu
WHERE menu_id IN (3415,3434,3435,3436,3437,3438,3450,3673,3700,3701,3702,3703,3704);

-- ============ 3. 执行后核验 ============
-- 期望：menus_left=0、bindings_left=0。
SELECT COUNT(*) AS menus_left
FROM sys_menu
WHERE menu_id IN (3415,3434,3435,3436,3437,3438,3450,3673,3700,3701,3702,3703,3704);

SELECT COUNT(*) AS bindings_left
FROM sys_role_menu
WHERE menu_id IN (3415,3434,3435,3436,3437,3438,3450,3673,3700,3701,3702,3703,3704);

-- ============================================================================
-- 回滚（按需手工执行，恢复 2026-12-26 快照）
-- ----------------------------------------------------------------------------
-- INSERT INTO `sys_menu` (`menu_id`, `menu_name`, `parent_id`, `order_num`, `path`, `component`, `query`, `route_name`, `is_frame`, `is_cache`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`, `update_by`, `update_time`, `remark`) VALUES
-- (3415,'维修工单',3667,3,'repair','gad/eam/maintenance/repair/index',NULL,'AssetRepair',1,0,'C','0','0','eam:repair:list','tool','admin','2026-12-02 00:24:36','admin','2026-12-05 14:47:36','报修/维修/完结'),
-- (3434,'维修查询',3415,1,'repair','gad/eam/maintenance/repair/index',NULL,'',1,0,'F','0','0','eam:repair:query','#','admin','2026-12-02 00:24:36','admin','2026-12-05 14:47:36',''),
-- (3435,'维修报修',3415,2,'repair','gad/eam/maintenance/repair/index',NULL,'',1,0,'F','0','0','eam:repair:add','#','admin','2026-12-02 00:24:36','admin','2026-12-05 14:47:36',''),
-- (3436,'开始维修',3415,3,'repair','gad/eam/maintenance/repair/index',NULL,'',1,0,'F','0','0','eam:repair:start','#','admin','2026-12-02 00:24:36','admin','2026-12-05 14:47:36',''),
-- (3437,'完结核验',3415,4,'repair','gad/eam/maintenance/repair/index',NULL,'',1,0,'F','0','0','eam:repair:complete','#','admin','2026-12-02 00:24:36','admin','2026-12-05 14:47:36',''),
-- (3438,'无法修复',3415,5,'repair','gad/eam/maintenance/repair/index',NULL,'',1,0,'F','0','0','eam:repair:unrepairable','#','admin','2026-12-02 00:24:36','admin','2026-12-05 14:47:36','资产保持维修中，待报废处理'),
-- (3450,'备件登记',3415,6,'repair','gad/eam/maintenance/repair/index',NULL,'',1,0,'F','0','0','eam:repair:part','#','admin','2026-12-02 06:41:06','admin','2026-12-05 14:47:36',''),
-- (3673,'校准管理',3667,6,'calibration','gad/eam/maintenance/calibration/index',NULL,'',1,0,'C','0','0','eam:calibration:list','skill','admin','2026-12-05 14:47:36','',NULL,NULL),
-- (3700,'校准查询',3673,1,'',NULL,NULL,'',1,0,'F','0','0','eam:calibration:query','#','admin','2026-12-05 14:47:36','',NULL,NULL),
-- (3701,'校准新增',3673,2,'',NULL,NULL,'',1,0,'F','0','0','eam:calibration:add','#','admin','2026-12-05 14:47:36','',NULL,NULL),
-- (3702,'校准修改',3673,3,'',NULL,NULL,'',1,0,'F','0','0','eam:calibration:edit','#','admin','2026-12-05 14:47:36','',NULL,NULL),
-- (3703,'校准删除',3673,4,'',NULL,NULL,'',1,0,'F','0','0','eam:calibration:remove','#','admin','2026-12-05 14:47:36','',NULL,NULL),
-- (3704,'校准续期',3673,5,'',NULL,NULL,'',1,0,'F','0','0','eam:calibration:renew','#','admin','2026-12-05 14:47:36','',NULL,NULL);
--
-- INSERT INTO `sys_role_menu` (`role_id`, `menu_id`) VALUES
-- (2,3415),(2,3434),(2,3435),(2,3436),(2,3437),(2,3438),(2,3450),
-- (2199000000000000016,3415),(2199000000000000016,3434),(2199000000000000016,3435),
-- (2199000000000000016,3436),(2199000000000000016,3437),(2199000000000000016,3438),
-- (2199000000000000016,3450),(2199000000000000016,3673),(2199000000000000016,3700),
-- (2199000000000000016,3701),(2199000000000000016,3702),(2199000000000000016,3703),
-- (2199000000000000016,3704);
-- ============================================================================
