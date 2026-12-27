-- ============================================================
-- GAD-03 办公资源管理 批次4B：资源档案 / 资源批次 / 批次转换 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（3）：资源档案 / 资源批次 / 批次转换
--   按钮（17）：与 ResourceArchivePermissions / ResourceBatchPermissions /
--               ResourceConversionPermissions 常量一一对应（合计 20 个权限码，含页面 list 权限）
--     * 资源档案：5650-5659（archive:list 为页面权限；query/add/edit/status/confirm/version/source/location/ownership）
--     * 资源批次：5665-5666（batch:list 为页面权限；query）
--     * 批次转换：5670-5677（conversion:list 为页面权限；query/add/edit/submit/review/complete/cancel）
--   菜单 ID 段：5650-5677
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5650 AND 5677;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5650 AND 5677;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5650 AS menu_id, '资源档案' AS menu_name, 76 AS order_num,
           'resource-archive' AS path, 'gad/resource/archive/index' AS component,
           'gad:resource:archive:list' AS perms, 'GAD-03.2 办公资源档案' AS remark
    UNION ALL SELECT 5665, '资源批次', 77, 'resource-batch', 'gad/resource/batch/index',
           'gad:resource:batch:list', 'GAD-03.2 批量资源批次'
    UNION ALL SELECT 5670, '批次转换', 78, 'resource-conversion', 'gad/resource/conversion/index',
           'gad:resource:conversion:list', 'GAD-03.2 资源形态转换'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-03 办公资源管理'
FROM (
    SELECT 5651 AS menu_id, '资源档案查询' AS menu_name, 5650 AS parent_id, 1 AS order_num, 'gad:resource:archive:query' AS perms
    UNION ALL SELECT 5652, '资源档案新增', 5650, 2, 'gad:resource:archive:add'
    UNION ALL SELECT 5653, '资源档案修改', 5650, 3, 'gad:resource:archive:edit'
    UNION ALL SELECT 5654, '资源档案状态变更', 5650, 4, 'gad:resource:archive:status'
    UNION ALL SELECT 5655, '资源建档确认', 5650, 5, 'gad:resource:archive:confirm'
    UNION ALL SELECT 5656, '资源档案版本查看', 5650, 6, 'gad:resource:archive:version'
    UNION ALL SELECT 5657, '资源来源查看', 5650, 7, 'gad:resource:archive:source'
    UNION ALL SELECT 5658, '资源地点变更', 5650, 8, 'gad:resource:archive:location'
    UNION ALL SELECT 5659, '资源归属变更', 5650, 9, 'gad:resource:archive:ownership'
    UNION ALL SELECT 5666, '资源批次查询', 5665, 1, 'gad:resource:batch:query'
    UNION ALL SELECT 5671, '转换单查询', 5670, 1, 'gad:resource:conversion:query'
    UNION ALL SELECT 5672, '转换单新增', 5670, 2, 'gad:resource:conversion:add'
    UNION ALL SELECT 5673, '转换单修改', 5670, 3, 'gad:resource:conversion:edit'
    UNION ALL SELECT 5674, '转换单提交', 5670, 4, 'gad:resource:conversion:submit'
    UNION ALL SELECT 5675, '转换单审核', 5670, 5, 'gad:resource:conversion:review'
    UNION ALL SELECT 5676, '转换单完成', 5670, 6, 'gad:resource:conversion:complete'
    UNION ALL SELECT 5677, '转换单取消', 5670, 7, 'gad:resource:conversion:cancel'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5650 AND 5677
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5650 AND 5677) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5650 AND 5677) AS grants_added;
