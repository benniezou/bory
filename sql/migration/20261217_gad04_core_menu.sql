-- ============================================================
-- GAD-04 会议管理 批次5C：正式会议 / 会议会议室关联 / 参会人员 / 会议通知 / 参会人员变更历史 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（5）：正式会议 / 会议会议室关联 / 参会人员 / 会议通知 / 参会人员变更历史
--   按钮（23）：与 MeetingInfoPermissions / MeetingRoomRelPermissions /
--               MeetingAttendeePermissions / MeetingNotificationPermissions /
--               MeetingAttendeeHistoryPermissions 常量一一对应
--               （合计 28 个权限码，含页面 list 权限）
--     * 正式会议：6100-6107（info:list 为页面权限；query/add/edit/ready/postpone/reschedule/cancel）
--     * 会议会议室关联：6110-6114（meeting-room-rel:list 为页面权限；query/add/edit/remove）
--     * 参会人员：6120-6127（attendee:list 为页面权限；query/add/edit/remove/invite/respond/attendance）
--     * 会议通知：6130-6135（notification:list 为页面权限；query/add/send/fail/cancel）
--     * 参会人员变更历史：6140（只读页面，attendee-history:list 为页面权限，无按钮）
--   菜单 ID 段：6100-6149
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6100 AND 6149;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6100 AND 6149;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6100 AS menu_id, '正式会议' AS menu_name, 101 AS order_num,
           'meeting-info' AS path, 'gad/meeting/info/index' AS component,
           'gad:meeting:info:list' AS perms, 'GAD-04.1 正式会议主档' AS remark
    UNION ALL SELECT 6110, '会议会议室关联', 102, 'meeting-room-rel', 'gad/meeting/meeting-room-rel/index',
           'gad:meeting:meeting-room-rel:list', 'GAD-04.2 正式会议与会议室关联'
    UNION ALL SELECT 6120, '参会人员', 103, 'meeting-attendee', 'gad/meeting/attendee/index',
           'gad:meeting:attendee:list', 'GAD-04.3 会议参会人员'
    UNION ALL SELECT 6130, '会议通知', 104, 'meeting-notification', 'gad/meeting/notification/index',
           'gad:meeting:notification:list', 'GAD-04.4 会议邀请及通知记录'
    UNION ALL SELECT 6140, '参会人员变更历史', 105, 'meeting-attendee-history', 'gad/meeting/attendee-history/index',
           'gad:meeting:attendee-history:list', 'GAD-04.5 会议参会人员变更历史'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-04 会议管理'
FROM (
    SELECT 6101 AS menu_id, '正式会议查询' AS menu_name, 6100 AS parent_id, 1 AS order_num, 'gad:meeting:info:query' AS perms
    UNION ALL SELECT 6102, '正式会议新增', 6100, 2, 'gad:meeting:info:add'
    UNION ALL SELECT 6103, '正式会议修改', 6100, 3, 'gad:meeting:info:edit'
    UNION ALL SELECT 6104, '正式会议就绪', 6100, 4, 'gad:meeting:info:ready'
    UNION ALL SELECT 6105, '正式会议延期', 6100, 5, 'gad:meeting:info:postpone'
    UNION ALL SELECT 6106, '正式会议改期', 6100, 6, 'gad:meeting:info:reschedule'
    UNION ALL SELECT 6107, '正式会议取消', 6100, 7, 'gad:meeting:info:cancel'
    UNION ALL SELECT 6111, '会议室关联查询', 6110, 1, 'gad:meeting:meeting-room-rel:query'
    UNION ALL SELECT 6112, '会议室关联新增', 6110, 2, 'gad:meeting:meeting-room-rel:add'
    UNION ALL SELECT 6113, '会议室关联修改', 6110, 3, 'gad:meeting:meeting-room-rel:edit'
    UNION ALL SELECT 6114, '会议室关联移除', 6110, 4, 'gad:meeting:meeting-room-rel:remove'
    UNION ALL SELECT 6121, '参会人员查询', 6120, 1, 'gad:meeting:attendee:query'
    UNION ALL SELECT 6122, '参会人员新增', 6120, 2, 'gad:meeting:attendee:add'
    UNION ALL SELECT 6123, '参会人员修改', 6120, 3, 'gad:meeting:attendee:edit'
    UNION ALL SELECT 6124, '参会人员移除', 6120, 4, 'gad:meeting:attendee:remove'
    UNION ALL SELECT 6125, '参会人员邀请', 6120, 5, 'gad:meeting:attendee:invite'
    UNION ALL SELECT 6126, '参会人员响应邀请', 6120, 6, 'gad:meeting:attendee:respond'
    UNION ALL SELECT 6127, '参会人员出勤登记', 6120, 7, 'gad:meeting:attendee:attendance'
    UNION ALL SELECT 6131, '会议通知查询', 6130, 1, 'gad:meeting:notification:query'
    UNION ALL SELECT 6132, '会议通知新增', 6130, 2, 'gad:meeting:notification:add'
    UNION ALL SELECT 6133, '会议通知标记已发送', 6130, 3, 'gad:meeting:notification:send'
    UNION ALL SELECT 6134, '会议通知标记失败', 6130, 4, 'gad:meeting:notification:fail'
    UNION ALL SELECT 6135, '会议通知取消', 6130, 5, 'gad:meeting:notification:cancel'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6100 AND 6149
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6100 AND 6149) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6100 AND 6149) AS grants_added;
