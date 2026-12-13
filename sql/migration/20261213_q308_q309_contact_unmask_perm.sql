-- 20261213_q308_q309_contact_unmask_perm.sql
-- Q308 / BORY-12-0362（客户联系人手机号明文越权）+ Q309 / BORY-12-0363（供应商联系人无脱敏）
-- 权限种子：新增两个独立按钮权限，默认不授予任何角色。
--   customer:info:unmask     挂 customer:info:list（客户档案，menu_id=2154 同域）
--   supplier:contact:unmask  挂 supplier:info:list（供应商信息，menu_id=2137 同域）
-- 执行库：aerps（主库 mysql 容器）。
-- 备份：执行前 mysqldump aerps sys_menu → backups/20261213_q308_q309_sys_menu_pre_r27.sql.gz。
-- 幂等：按 perms NOT EXISTS 守卫，可安全重放。
-- 回滚：DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms IN ('customer:info:unmask','supplier:contact:unmask'));
--       DELETE FROM sys_menu WHERE perms IN ('customer:info:unmask','supplier:contact:unmask');
-- 执行后必须（授权侧，不在本脚本做）：本脚本不写 sys_role_menu，权限默认无人持有；
--       如需授予某角色，按最小权限原则单独审批。admin（userId=1）经 *:*:* 通配天然可用，无需授权行。

-- 1) 客户联系人手机号明文查看权限
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '客户手机号明文查看', m.`menu_id`, 26, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'customer:info:unmask', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'customer:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'customer:info:unmask')
LIMIT 1;

-- 2) 供应商联系人联系方式明文查看权限
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '联系人明文查看', m.`menu_id`, 16, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:contact:unmask', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:contact:unmask')
LIMIT 1;

-- 只读后置校验：两条权限各 1 行；sys_role_menu 中应无任何角色持有（默认不授予）
SELECT menu_id, menu_name, parent_id, order_num, perms FROM sys_menu
 WHERE perms IN ('customer:info:unmask','supplier:contact:unmask');
SELECT rm.role_id, m.perms
  FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
 WHERE m.perms IN ('customer:info:unmask','supplier:contact:unmask');
