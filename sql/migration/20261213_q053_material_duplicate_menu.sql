-- 20261213_q053_material_duplicate_menu.sql
-- Q053 / BORY-12-0126 重复物料检测报告端点伴生按钮权限登记。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306）。
-- 备份：执行前单表备份 sys_menu（沿用 backups/ 目录惯例，如
--       mysqldump aerps sys_menu | gzip > backups/20261213_q053_sys_menu.sql.gz）。
-- 原因：修复 Q053 新增 GET /material/info/duplicates 使用权限
--       material:info:duplicate（重复物料检测报告，只读）；
--       父节点以 perms='material:info:list' 的目录菜单（Q052 实测 menu_id=2172）定位。
-- 幂等：NOT EXISTS 守卫（同 perms 子按钮存在则 0 行插入），可安全重放。
-- 回滚：DELETE FROM sys_menu WHERE perms='material:info:duplicate';

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '重复检测', m.`menu_id`, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'material:info:duplicate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'material:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`parent_id` = m.`menu_id` AND x.`perms` = 'material:info:duplicate')
LIMIT 1;

-- 只读后置校验：应恰有 1 行 perms='material:info:duplicate'，parent_id 与「物料导入」同父。
SELECT menu_id, menu_name, parent_id, perms FROM sys_menu WHERE perms='material:info:duplicate';

-- 附：存量重复组全量清单口径（治理产出方式，只读 SELECT，可在报告端点分页之外直接跑）：
-- SELECT material_name, IFNULL(spec_model,'') AS spec, base_unit_id, COUNT(*) AS cnt
--   FROM aerps.material WHERE del_flag='0'
--   GROUP BY material_name, IFNULL(spec_model,''), base_unit_id
--   HAVING COUNT(*) > 1 ORDER BY cnt DESC, material_name;
