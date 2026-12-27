-- ============================================================
-- GAD-01 基础管理 → 编码流水 下线清理（统一使用系统编码规则引擎 sys_number_rule）
--   背景：GAD 各业务编号已全部经 BusinessNumberGenerator → BusinessNumberService 走
--        系统统一编码规则（sys_number_rule / sys_number_sequence / sys_number_log）；
--        GAD 自建 gad_code_sequence 流水表（0 行）与 7700 编码流水页面为重复能力，予以移除。
--   1. 删除 基础管理(7716) → 编码流水 菜单 7700 及按钮 7701-7704 的角色授权与菜单行；
--   2. 删除空表 gad_code_sequence；
--   3. 保留 sys_schema_migration 中 20261217_gad01_code_sequence_schema.sql /
--      20261217_gad01_support_menu.sql 的历史登记（幂等记录 7710-7714 菜单仍有效）。
--
-- 幂等：DELETE + DROP TABLE IF EXISTS，可重复执行。
-- 回滚：
--   1) CREATE TABLE gad_code_sequence（见 20261217_gad01_code_sequence_schema.sql）
--   2) 按 20261217_gad01_support_menu.sql 重新插入 7700-7704 并授权 role_id=1
--   （清理前数据备份见移除时 /tmp/bory_remove_code_sequence_backup.json）
-- ============================================================

SET NAMES utf8mb4;

DELETE FROM sys_role_menu
WHERE menu_id BETWEEN 7700 AND 7704;

DELETE FROM sys_menu
WHERE menu_id BETWEEN 7701 AND 7704;

DELETE FROM sys_menu
WHERE menu_id = 7700;

DROP TABLE IF EXISTS gad_code_sequence;

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7700 AND 7704) AS menus_left,
       (SELECT COUNT(*) FROM sys_role_menu WHERE menu_id BETWEEN 7700 AND 7704) AS grants_left;
