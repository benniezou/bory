-- ============================================================
-- GAD-06 宿舍管理 批次6E：宿舍访客登记 / 宿舍公共区域使用记录 /
--                         宿舍业务异常记录 / 宿舍统计快照 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：宿舍访客登记 / 宿舍公共区域使用 / 宿舍业务异常 / 宿舍统计快照
--   按钮（24）：与 DormVisitorPermissions / DormCommonAreaUsagePermissions /
--               DormExceptionPermissions / DormStatisticsSnapshotPermissions 常量一一对应
--               （合计 28 个权限码，含页面 list 权限）
--     * 宿舍访客登记：6700-6708（visitor:list 为页面权限；query/add/edit/confirm/reject/cancel/arrive/leave）
--     * 宿舍公共区域使用：6710-6718（common-area-usage:list 为页面权限；query/add/edit/confirm/reject/cancel/start/complete）
--     * 宿舍业务异常：6720-6726（exception:list 为页面权限；query/add/edit/assign/resolve/verify）
--     * 宿舍统计快照：6730-6732（statistics-snapshot:list 为页面权限；query/generate）
--   菜单 ID 段：6700-6732（区块 6700-6799）
--   页面 order_num：158-161（顺序承接批次6D）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6700 AND 6799;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6700 AND 6799;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6700 AS menu_id, '宿舍访客登记' AS menu_name, 158 AS order_num,
           'dorm-visitor' AS path, 'gad/dorm/daily/visitor/index' AS component,
           'gad:dorm:visitor:list' AS perms, 'GAD-06.27 宿舍访客登记' AS remark
    UNION ALL SELECT 6710, '宿舍公共区域使用', 159, 'dorm-common-area-usage',
           'gad/dorm/daily/common-area-usage/index',
           'gad:dorm:common-area-usage:list', 'GAD-06.28 宿舍公共区域使用记录'
    UNION ALL SELECT 6720, '宿舍业务异常', 160, 'dorm-exception',
           'gad/dorm/daily/exception/index',
           'gad:dorm:exception:list', 'GAD-06.29 宿舍业务异常记录'
    UNION ALL SELECT 6730, '宿舍统计快照', 161, 'dorm-statistics-snapshot',
           'gad/dorm/daily/statistics-snapshot/index',
           'gad:dorm:statistics-snapshot:list', 'GAD-06.30 宿舍统计快照'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-06 宿舍管理'
FROM (
    SELECT 6701 AS menu_id, '访客登记查询' AS menu_name, 6700 AS parent_id, 1 AS order_num, 'gad:dorm:visitor:query' AS perms
    UNION ALL SELECT 6702, '访客登记新增', 6700, 2, 'gad:dorm:visitor:add'
    UNION ALL SELECT 6703, '访客登记修改', 6700, 3, 'gad:dorm:visitor:edit'
    UNION ALL SELECT 6704, '访客登记确认', 6700, 4, 'gad:dorm:visitor:confirm'
    UNION ALL SELECT 6705, '访客登记拒绝', 6700, 5, 'gad:dorm:visitor:reject'
    UNION ALL SELECT 6706, '访客登记取消', 6700, 6, 'gad:dorm:visitor:cancel'
    UNION ALL SELECT 6707, '访客到达登记', 6700, 7, 'gad:dorm:visitor:arrive'
    UNION ALL SELECT 6708, '访客离开登记', 6700, 8, 'gad:dorm:visitor:leave'
    UNION ALL SELECT 6711, '公共区域使用查询', 6710, 1, 'gad:dorm:common-area-usage:query'
    UNION ALL SELECT 6712, '公共区域使用新增', 6710, 2, 'gad:dorm:common-area-usage:add'
    UNION ALL SELECT 6713, '公共区域使用修改', 6710, 3, 'gad:dorm:common-area-usage:edit'
    UNION ALL SELECT 6714, '公共区域使用确认', 6710, 4, 'gad:dorm:common-area-usage:confirm'
    UNION ALL SELECT 6715, '公共区域使用拒绝', 6710, 5, 'gad:dorm:common-area-usage:reject'
    UNION ALL SELECT 6716, '公共区域使用取消', 6710, 6, 'gad:dorm:common-area-usage:cancel'
    UNION ALL SELECT 6717, '公共区域开始使用', 6710, 7, 'gad:dorm:common-area-usage:start'
    UNION ALL SELECT 6718, '公共区域完成使用', 6710, 8, 'gad:dorm:common-area-usage:complete'
    UNION ALL SELECT 6721, '业务异常查询', 6720, 1, 'gad:dorm:exception:query'
    UNION ALL SELECT 6722, '业务异常新增', 6720, 2, 'gad:dorm:exception:add'
    UNION ALL SELECT 6723, '业务异常修改', 6720, 3, 'gad:dorm:exception:edit'
    UNION ALL SELECT 6724, '业务异常指派', 6720, 4, 'gad:dorm:exception:assign'
    UNION ALL SELECT 6725, '业务异常解决', 6720, 5, 'gad:dorm:exception:resolve'
    UNION ALL SELECT 6726, '业务异常复核关闭', 6720, 6, 'gad:dorm:exception:verify'
    UNION ALL SELECT 6731, '统计快照查询', 6730, 1, 'gad:dorm:statistics-snapshot:query'
    UNION ALL SELECT 6732, '统计快照生成', 6730, 2, 'gad:dorm:statistics-snapshot:generate'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6700 AND 6799
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6700 AND 6799) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6700 AND 6799) AS grants_added;
