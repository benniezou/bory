-- ============================================================
-- GAD-04 会议管理 批次5A：会议室档案 / 会议室分类 / 会议室分类关联 / 座位布局 / 办公资源 / 开放时段 / 特殊日历 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（6）：会议室档案 / 会议室分类 / 会议室座位布局 / 会议室办公资源 / 会议室开放时段 / 会议室特殊日历
--   按钮（26）：与 MeetingRoomPermissions / MeetingRoomCategoryPermissions / MeetingRoomCategoryRelPermissions /
--               MeetingRoomLayoutPermissions / MeetingRoomResourcePermissions / MeetingRoomOpeningPermissions /
--               MeetingRoomCalendarPermissions 常量一一对应
--               （合计 32 个权限码，含页面 list 权限）
--     * 会议室档案：6000-6005（room:list 为页面权限；query/add/edit/status/version）
--     * 会议室分类：6010-6014（room-category:list 为页面权限；query/add/edit/status）
--     * 会议室分类关联：6015-6017（无独立页面，挂于 6010；room-category-rel:list/add/remove）
--     * 会议室座位布局：6020-6024（room-layout:list 为页面权限；query/add/edit/status）
--     * 会议室办公资源：6025-6029（room-resource:list 为页面权限；query/add/edit/status）
--     * 会议室开放时段：6030-6033（room-opening:list 为页面权限；add/edit/delete）
--     * 会议室特殊日历：6035-6038（room-calendar:list 为页面权限；add/edit/delete）
--   菜单 ID 段：6000-6038
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6000 AND 6038;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6000 AND 6038;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6000 AS menu_id, '会议室档案' AS menu_name, 91 AS order_num,
           'meeting-room' AS path, 'gad/meeting/room/index' AS component,
           'gad:meeting:room:list' AS perms, 'GAD-04.1 会议室档案与配置' AS remark
    UNION ALL SELECT 6010, '会议室分类', 92, 'meeting-room-category', 'gad/meeting/room-category/index',
           'gad:meeting:room-category:list', 'GAD-04.2 会议室分类与关联'
    UNION ALL SELECT 6020, '会议室座位布局', 93, 'meeting-room-layout', 'gad/meeting/room-layout/index',
           'gad:meeting:room-layout:list', 'GAD-04.3 会议室座位布局'
    UNION ALL SELECT 6025, '会议室办公资源', 94, 'meeting-room-resource', 'gad/meeting/room-resource/index',
           'gad:meeting:room-resource:list', 'GAD-04.4 会议室办公资源配置'
    UNION ALL SELECT 6030, '会议室开放时段', 95, 'meeting-room-opening', 'gad/meeting/room-opening/index',
           'gad:meeting:room-opening:list', 'GAD-04.5 会议室常规开放时段'
    UNION ALL SELECT 6035, '会议室特殊日历', 96, 'meeting-room-calendar', 'gad/meeting/room-calendar/index',
           'gad:meeting:room-calendar:list', 'GAD-04.6 会议室特殊开放/关闭日期'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-04 会议管理'
FROM (
    SELECT 6001 AS menu_id, '会议室档案查询' AS menu_name, 6000 AS parent_id, 1 AS order_num, 'gad:meeting:room:query' AS perms
    UNION ALL SELECT 6002, '会议室档案新增', 6000, 2, 'gad:meeting:room:add'
    UNION ALL SELECT 6003, '会议室档案修改', 6000, 3, 'gad:meeting:room:edit'
    UNION ALL SELECT 6004, '会议室状态变更', 6000, 4, 'gad:meeting:room:status'
    UNION ALL SELECT 6005, '会议室版本与状态历史查询', 6000, 5, 'gad:meeting:room:version'
    UNION ALL SELECT 6011, '会议室分类查询', 6010, 1, 'gad:meeting:room-category:query'
    UNION ALL SELECT 6012, '会议室分类新增', 6010, 2, 'gad:meeting:room-category:add'
    UNION ALL SELECT 6013, '会议室分类修改', 6010, 3, 'gad:meeting:room-category:edit'
    UNION ALL SELECT 6014, '会议室分类状态变更', 6010, 4, 'gad:meeting:room-category:status'
    UNION ALL SELECT 6015, '会议室分类关联查询', 6010, 5, 'gad:meeting:room-category-rel:list'
    UNION ALL SELECT 6016, '会议室分类绑定', 6010, 6, 'gad:meeting:room-category-rel:add'
    UNION ALL SELECT 6017, '会议室分类解绑', 6010, 7, 'gad:meeting:room-category-rel:remove'
    UNION ALL SELECT 6021, '会议室座位布局查询', 6020, 1, 'gad:meeting:room-layout:query'
    UNION ALL SELECT 6022, '会议室座位布局新增', 6020, 2, 'gad:meeting:room-layout:add'
    UNION ALL SELECT 6023, '会议室座位布局修改', 6020, 3, 'gad:meeting:room-layout:edit'
    UNION ALL SELECT 6024, '会议室座位布局状态变更', 6020, 4, 'gad:meeting:room-layout:status'
    UNION ALL SELECT 6026, '会议室办公资源查询', 6025, 1, 'gad:meeting:room-resource:query'
    UNION ALL SELECT 6027, '会议室办公资源新增', 6025, 2, 'gad:meeting:room-resource:add'
    UNION ALL SELECT 6028, '会议室办公资源修改', 6025, 3, 'gad:meeting:room-resource:edit'
    UNION ALL SELECT 6029, '会议室办公资源状态变更', 6025, 4, 'gad:meeting:room-resource:status'
    UNION ALL SELECT 6031, '会议室开放时段新增', 6030, 1, 'gad:meeting:room-opening:add'
    UNION ALL SELECT 6032, '会议室开放时段修改', 6030, 2, 'gad:meeting:room-opening:edit'
    UNION ALL SELECT 6033, '会议室开放时段删除', 6030, 3, 'gad:meeting:room-opening:delete'
    UNION ALL SELECT 6036, '会议室特殊日历新增', 6035, 1, 'gad:meeting:room-calendar:add'
    UNION ALL SELECT 6037, '会议室特殊日历修改', 6035, 2, 'gad:meeting:room-calendar:edit'
    UNION ALL SELECT 6038, '会议室特殊日历删除', 6035, 3, 'gad:meeting:room-calendar:delete'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6000 AND 6038
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6000 AND 6038) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6000 AND 6038) AS grants_added;
