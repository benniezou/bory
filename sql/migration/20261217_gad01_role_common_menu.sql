-- ============================================================
-- GAD-01 行政基础管理 批次1B：角色权限 / 附件关联 / 操作审计 菜单与权限种子
--   父目录：4653（行政管理 / 基础管理）
--   页面（3）：GAD角色 / 附件关联 / 操作审计
--   按钮（11）：与 RolePermissions / FilePermissions / AuditPermissions 常量一一对应
--     * GAD角色：5151-5157（query/add/edit/enable/disable/permission/scope，list 为页面权限）
--     * 附件关联：5171-5173（query/bind/unbind，list 为页面权限）
--     * 操作审计：5181（query，list 为页面权限）
--   菜单 ID 段：5150-5199（已核对 sql/migration 现最大 menu_id < 5150）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5150 AND 5199;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5150 AND 5199;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5150 AS menu_id, 'GAD角色' AS menu_name, 35 AS order_num,
           'role' AS path, 'gad/base/role/index' AS component,
           'gad:base:role:list' AS perms, 'GAD-01 角色权限与数据范围' AS remark
    UNION ALL SELECT 5170, '附件关联', 36, 'file-relation', 'gad/base/file-relation/index',
           'gad:base:file:list', 'GAD-01 公共附件关系'
    UNION ALL SELECT 5180, '操作审计', 37, 'operation-audit', 'gad/base/operation-audit/index',
           'gad:base:audit:list', 'GAD-01 公共操作审计'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-01 行政基础管理'
FROM (
    SELECT 5151 AS menu_id, '角色查询' AS menu_name, 5150 AS parent_id, 1 AS order_num, 'gad:base:role:query' AS perms
    UNION ALL SELECT 5152, '角色新增', 5150, 2, 'gad:base:role:add'
    UNION ALL SELECT 5153, '角色修改', 5150, 3, 'gad:base:role:edit'
    UNION ALL SELECT 5154, '角色启用', 5150, 4, 'gad:base:role:enable'
    UNION ALL SELECT 5155, '角色停用', 5150, 5, 'gad:base:role:disable'
    UNION ALL SELECT 5156, '角色权限配置', 5150, 6, 'gad:base:role:permission'
    UNION ALL SELECT 5157, '角色数据范围配置', 5150, 7, 'gad:base:role:scope'
    UNION ALL SELECT 5171, '附件关联查询', 5170, 1, 'gad:base:file:query'
    UNION ALL SELECT 5172, '附件绑定', 5170, 2, 'gad:base:file:bind'
    UNION ALL SELECT 5173, '附件解绑', 5170, 3, 'gad:base:file:unbind'
    UNION ALL SELECT 5181, '操作审计查询', 5180, 1, 'gad:base:audit:query'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5150 AND 5199
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5150 AND 5199) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5150 AND 5199) AS grants_added;
