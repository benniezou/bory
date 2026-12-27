-- ============================================================================
-- 20261223_customer_owner_obsolete_menu_cleanup.sql
-- BORY ERP 客户档案失效权限菜单清理（customer:owner:add），幂等
--
-- 一、背景
--   负责人移交接口 PUT /customer/owner/assign 已收口为 customer:info:assign，
--   全仓库代码（后端 @PreAuthorize / 前端 v-hasPermi）均不再引用 customer:owner:add。
--   菜单 3146「负责人移交」（F 类，parent_id=2154）及其角色绑定已失效。
--
-- 二、变更范围
--   1) 删除 sys_role_menu 中 menu_id=3146 的残留绑定（当前仅 common 角色）。
--   2) 从 sys_menu 删除 menu_id=3146 的失效按钮菜单（无子菜单）。
--   仅匹配 perms='customer:owner:add' 且 parent_id=2154 且 menu_type='F'，防止误删。
--
-- 三、幂等策略
--   两条 DELETE 均带原始特征条件；重复执行影响行数为 0。
--
-- 四、回滚（人工确认后执行，默认不执行）
--   INSERT INTO sys_menu
--     (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
--      is_frame, is_cache, menu_type, visible, status, perms, icon,
--      create_by, create_time, update_by, update_time, remark)
--   SELECT 3146, '负责人移交', 2154, 22, '', NULL, NULL, '',
--          1, 0, 'F', 0, 0, 'customer:owner:add', '#',
--          'admin', '2026-11-30 05:45:55', NULL, NULL, '移交同时写主档与履历'
--   WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3146);
--   INSERT INTO sys_role_menu (role_id, menu_id)
--   SELECT r.role_id, 3146 FROM sys_role r
--   WHERE r.role_key = 'common' AND r.del_flag = '0'
--     AND NOT EXISTS (SELECT 1 FROM sys_role_menu x
--                     WHERE x.role_id = r.role_id AND x.menu_id = 3146);
-- ============================================================================
SET NAMES utf8mb4;

DELETE rm
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.menu_id = 3146
  AND m.perms = 'customer:owner:add'
  AND m.parent_id = 2154
  AND m.menu_type = 'F';

DELETE FROM sys_menu
WHERE menu_id = 3146
  AND perms = 'customer:owner:add'
  AND parent_id = 2154
  AND menu_type = 'F';

-- ---------- 后置校验（只读） ----------
SELECT 'obsolete_menu_3146' AS chk, COUNT(*) AS cnt
FROM sys_menu
WHERE menu_id = 3146 OR perms = 'customer:owner:add';

SELECT 'obsolete_role_binding_3146' AS chk, COUNT(*) AS cnt
FROM sys_role_menu
WHERE menu_id = 3146;
