-- ============================================================
-- GAD-03 办公资源管理 批次4C2：资源导入 / 资源导出 / 查询方案 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（3）：资源导入 / 资源导出 / 查询方案
--   按钮（16）：与 ResourceImportBatchPermissions / ResourceExportTaskPermissions /
--               ResourceQueryProfilePermissions 常量一一对应（合计 19 个权限码，含页面 list 权限）
--     * 资源导入：5755-5761（import:list 为页面权限；query/add/precheck/confirm/cancel/line）
--     * 资源导出：5770-5775（export:list 为页面权限；query/add/complete/fail/expire）
--     * 查询方案：5785-5790（query-profile:list 为页面权限；query/add/edit/delete/default）
--   菜单 ID 段：5755-5790
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5755 AND 5790;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5755 AND 5790;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5755 AS menu_id, '资源导入' AS menu_name, 83 AS order_num,
           'resource-import' AS path, 'gad/resource/import-batch/index' AS component,
           'gad:resource:import:list' AS perms, 'GAD-03.4 办公资源导入' AS remark
    UNION ALL SELECT 5770, '资源导出', 84, 'resource-export', 'gad/resource/export-task/index',
           'gad:resource:export:list', 'GAD-03.4 办公资源导出'
    UNION ALL SELECT 5785, '查询方案', 85, 'query-profile', 'gad/resource/query-profile/index',
           'gad:resource:query-profile:list', 'GAD-03.4 个人查询方案'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-03 办公资源管理'
FROM (
    SELECT 5756 AS menu_id, '资源导入查询' AS menu_name, 5755 AS parent_id, 1 AS order_num, 'gad:resource:import:query' AS perms
    UNION ALL SELECT 5757, '资源导入新增', 5755, 2, 'gad:resource:import:add'
    UNION ALL SELECT 5758, '资源导入预检', 5755, 3, 'gad:resource:import:precheck'
    UNION ALL SELECT 5759, '资源导入确认', 5755, 4, 'gad:resource:import:confirm'
    UNION ALL SELECT 5760, '资源导入取消', 5755, 5, 'gad:resource:import:cancel'
    UNION ALL SELECT 5761, '资源导入明细维护', 5755, 6, 'gad:resource:import:line'
    UNION ALL SELECT 5771, '资源导出查询', 5770, 1, 'gad:resource:export:query'
    UNION ALL SELECT 5772, '资源导出新增', 5770, 2, 'gad:resource:export:add'
    UNION ALL SELECT 5773, '资源导出完成', 5770, 3, 'gad:resource:export:complete'
    UNION ALL SELECT 5774, '资源导出失败', 5770, 4, 'gad:resource:export:fail'
    UNION ALL SELECT 5775, '资源导出过期', 5770, 5, 'gad:resource:export:expire'
    UNION ALL SELECT 5786, '查询方案查询', 5785, 1, 'gad:resource:query-profile:query'
    UNION ALL SELECT 5787, '查询方案新增', 5785, 2, 'gad:resource:query-profile:add'
    UNION ALL SELECT 5788, '查询方案修改', 5785, 3, 'gad:resource:query-profile:edit'
    UNION ALL SELECT 5789, '查询方案删除', 5785, 4, 'gad:resource:query-profile:delete'
    UNION ALL SELECT 5790, '查询方案设为默认', 5785, 5, 'gad:resource:query-profile:default'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5755 AND 5790
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5755 AND 5790) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5755 AND 5790) AS grants_added;
