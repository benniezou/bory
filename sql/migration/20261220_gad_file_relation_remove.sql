-- 20261220_gad_file_relation_remove.sql
-- 移除旧 GAD 业务附件关联文件管理（已被统一文件管理模块取代）：
--   1) 删除菜单 5170 附件关联 / 5171 查询 / 5172 绑定 / 5173 解绑 及其角色授权；
--   2) 删除旧表 gad_file_relation（执行前已核对表内 0 行；脚本内置非空保护，非空时跳过 DROP）。
-- 说明：原建表/建菜单迁移脚本已登记不可修改，本脚本作为其后置清理脚本执行。
-- 幂等：DELETE 按主键/菜单区间；DROP 仅当表存在且行数为 0。
-- 回滚：旧表结构可从原登记迁移重建（gad_file_relation 建表 DDL），菜单历史数据需备份恢复。
SET NAMES utf8mb4;

-- ============ 1) 菜单及角色授权 ============
DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5170 AND 5173;
DELETE FROM sys_menu WHERE menu_id BETWEEN 5170 AND 5173;

-- ============ 2) 旧表（非空保护） ============
SET @gfr_exists = (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'gad_file_relation');
SET @gfr_rows = 0;
SET @gfr_sql = IF(@gfr_exists = 1, 'SELECT COUNT(*) INTO @gfr_rows FROM gad_file_relation', 'DO 0');
PREPARE gfr_stmt FROM @gfr_sql;
EXECUTE gfr_stmt;
DEALLOCATE PREPARE gfr_stmt;
SET @gfr_sql = IF(@gfr_exists = 1 AND @gfr_rows = 0, 'DROP TABLE gad_file_relation', 'DO 0');
PREPARE gfr_stmt FROM @gfr_sql;
EXECUTE gfr_stmt;
DEALLOCATE PREPARE gfr_stmt;
SELECT @gfr_exists AS table_existed, @gfr_rows AS row_count_at_check;

-- 后置校验（只读）
SELECT COUNT(*) AS remaining_menus FROM sys_menu WHERE menu_id BETWEEN 5170 AND 5173;
SELECT COUNT(*) AS remaining_table FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'gad_file_relation';
