-- 20261228_pm_project_link_menus.sql
-- PM-69-D / BORY-12-0336：project_id 下沉方案 A 伴生按钮权限登记
--   （三域 bind/rebind/unbind 九个独立权限点 + PM 留痕查询一点，D08/§8.4）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306；待用户授权后执行）。
-- 备份：执行前单表备份 sys_menu（mysqldump --single-transaction aerps sys_menu | gzip > backups/...）。
--
-- 原因：关联变更端点不复用各域 add/edit——「能建单就能改历史归属」违反 D08 独立权限点要求；
--   REBIND/UNBIND 与 BIND 分离收口。留痕查询按 §8.4 建议挂 pm 域独立读码 pm:project:link:query
--   （不蹭 pm:project:query，便于角色最小授权）。权限码三段式对齐各域既有前缀实测：
--   MES=production:order:*、QMS=qms:task:*、EAM=eam:repair:*（D08「按各域既有前缀惯例校准」）。
-- 幂等：菜单 INSERT 按 perms NOT EXISTS 守卫，重复执行为 0 行空操作；
--   父菜单缺失时静默跳过 0 行，需先确认锚点菜单存在再重放。
-- 回滚：
--   DELETE FROM sys_menu WHERE perms IN (
--     'production:order:project:bind','production:order:project:rebind','production:order:project:unbind',
--     'qms:task:project:bind','qms:task:project:rebind','qms:task:project:unbind',
--     'eam:repair:project:bind','eam:repair:project:rebind','eam:repair:project:unbind',
--     'pm:project:link:query');
--   （回滚代码分支需同步移除 /project 端点，避免按钮指向 404。）
-- 执行后：deploy/scripts/register-migration.sh sql/migration/20261228_pm_project_link_menus.sql "PM 关联下沉按钮权限"。
-- 授权：不写 sys_role_menu（默认不授予，admin 通配可用），由业务方按角色分配。

SET NAMES utf8mb4;

-- ---------- 1) MES 生产工单（父节点：perms='production:order:list' 的 C 菜单） ----------
INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '工单关联项目', m.`menu_id`, 21, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'production:order:project:bind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'production:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'production:order:project:bind')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '工单改关联项目', m.`menu_id`, 22, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'production:order:project:rebind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'production:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'production:order:project:rebind')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '工单清空项目关联', m.`menu_id`, 23, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'production:order:project:unbind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'production:order:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'production:order:project:unbind')
LIMIT 1;

-- ---------- 2) QMS 检验任务（父节点：perms='qms:task:list' 的 C 菜单） ----------
INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '任务关联项目', m.`menu_id`, 21, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'qms:task:project:bind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'qms:task:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'qms:task:project:bind')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '任务改关联项目', m.`menu_id`, 22, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'qms:task:project:rebind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'qms:task:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'qms:task:project:rebind')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '任务清空项目关联', m.`menu_id`, 23, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'qms:task:project:unbind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'qms:task:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'qms:task:project:unbind')
LIMIT 1;

-- ---------- 3) EAM 维修工单（父节点：perms='eam:repair:list' 的 C 菜单，实测 menu_id=3415） ----------
INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '维修关联项目', m.`menu_id`, 21, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:project:bind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'eam:repair:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'eam:repair:project:bind')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '维修改关联项目', m.`menu_id`, 22, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:project:rebind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'eam:repair:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'eam:repair:project:rebind')
LIMIT 1;

INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '维修清空项目关联', m.`menu_id`, 23, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'eam:repair:project:unbind', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'eam:repair:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'eam:repair:project:unbind')
LIMIT 1;

-- ---------- 4) PM 留痕查询（父节点：perms='pm:project:list' 的 C 菜单，实测 menu_id=3901） ----------
INSERT INTO `sys_menu`
    (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,
     `menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '项目关联变更查询', m.`menu_id`, 31, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:link:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'pm:project:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'pm:project:link:query')
LIMIT 1;

-- ============================================================
-- 只读后置校验：
-- 1) 父菜单锚点齐备（期望 4 行；缺行说明锚点菜单不在库，先补父菜单再重放本脚本）
-- SELECT menu_id, menu_name, perms FROM sys_menu
--  WHERE perms IN ('production:order:list','qms:task:list','eam:repair:list','pm:project:list')
--    AND menu_type = 'C';
-- 2) 十个新权限码各恰 1 行（期望 perm_cnt = 10）
-- SELECT COUNT(DISTINCT perms) AS perm_cnt FROM sys_menu WHERE perms LIKE '%:project:bind'
--    OR perms LIKE '%:project:rebind' OR perms LIKE '%:project:unbind' OR perms = 'pm:project:link:query';
-- ============================================================
