-- 20261213_q052_material_import_menu.sql
-- Q052 / BORY-12-0125 物料导入端点伴生按钮权限登记。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
-- 备份：执行前单表备份 sys_menu（backups/20261213_Q052_Q042_prefx.sql.gz）。
-- 原因：修复 Q052 新增 POST /material/info/importData 使用权限
--       material:info:import，仓内无 material 菜单 seed 先例，需补按钮权限行；
--       父节点以 perms='material:info:list' 的目录菜单（实测 menu_id=2172）定位。
-- 幂等：NOT EXISTS 守卫（同 perms 子按钮存在则 0 行插入），可安全重放。
-- 回滚：DELETE FROM sys_menu WHERE perms='material:info:import';

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '物料导入', m.`menu_id`, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:info:import', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:info:import')
LIMIT 1;

-- 只读后置校验：应恰有 1 行 perms='material:info:import'，parent_id=2172。
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu WHERE perms = 'material:info:import';
