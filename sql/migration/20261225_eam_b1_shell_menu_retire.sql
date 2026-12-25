-- ============================================================================
-- 20261225_eam_b1_shell_menu_retire.sql
-- EAM-B1 空壳清退：删除旧点检(3671)与旧保养(3672)菜单及其按钮子项（共 22 行）。
--   背景：EAM-00-B 矩阵 RETIRE；后端 /eam/inspection、/eam/maintenance 控制器与
--     服务链已同批删除（git 提交 EAM-B1）。现役入口不受影响：
--     新点检走「行政管理→巡检」(7901-7904/7931, gad:insp:*)，
--     新保养走「设备管理→保养标准/计划/工单」(7921-7923, gad:eam:maint:*)。
--   留痕：删除前整行备份至 zz_backup_sys_menu_20261225_eam_b1。
--   执行库：aerps；执行后登记：
--     ./deploy/scripts/register-migration.sh sql/migration/20261225_eam_b1_shell_menu_retire.sql "EAM-B1旧点检保养菜单清退"
--   幂等：按主键删除，重复执行影响 0 行。
--   回滚：INSERT INTO sys_menu SELECT * FROM zz_backup_sys_menu_20261225_eam_b1;
--     （sys_role_menu 授权关系不可复原自本表，如需精确回滚先用备份库快照）
-- ============================================================================
SET NAMES utf8mb4;

-- ============ 0. 执行前只读核查（期望 hit=22；不符先停下人工核对） ============
SELECT COUNT(*) AS hit FROM sys_menu
WHERE menu_id IN (3671, 3672, 3694, 3695, 3696, 3697, 3698, 3699,
                  3707, 3708, 3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716, 3717, 3718, 3719, 3720);

-- 防呆：确认没有清单外的子项挂在这两个父菜单下（期望 0）
SELECT COUNT(*) AS unexpected_children FROM sys_menu
WHERE parent_id IN (3671, 3672)
  AND menu_id NOT IN (3694, 3695, 3696, 3697, 3698, 3699,
                      3707, 3708, 3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716, 3717, 3718, 3719, 3720);

-- ============ 1. 备份留痕 ============
CREATE TABLE IF NOT EXISTS zz_backup_sys_menu_20261225_eam_b1 LIKE sys_menu;
INSERT INTO zz_backup_sys_menu_20261225_eam_b1
SELECT * FROM sys_menu
WHERE menu_id IN (3671, 3672, 3694, 3695, 3696, 3697, 3698, 3699,
                  3707, 3708, 3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716, 3717, 3718, 3719, 3720);

-- ============ 2. 删除角色关联与菜单 ============
DELETE FROM sys_role_menu WHERE menu_id IN (3671, 3672, 3694, 3695, 3696, 3697, 3698, 3699,
                  3707, 3708, 3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716, 3717, 3718, 3719, 3720);

DELETE FROM sys_menu
WHERE menu_id IN (3671, 3672, 3694, 3695, 3696, 3697, 3698, 3699,
                  3707, 3708, 3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716, 3717, 3718, 3719, 3720);

-- ============ 3. 执行后核查（期望 remaining=0、backup_rows=22） ============
SELECT COUNT(*) AS remaining FROM sys_menu
WHERE menu_id IN (3671, 3672, 3694, 3695, 3696, 3697, 3698, 3699,
                  3707, 3708, 3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716, 3717, 3718, 3719, 3720);
SELECT COUNT(*) AS backup_rows FROM zz_backup_sys_menu_20261225_eam_b1;
