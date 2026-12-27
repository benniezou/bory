-- ============================================================
-- GAD-04 会议管理 批次5B：会议预约 / 会议申请 / 会议安排 / 审核历史 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：会议预约 / 会议申请 / 会议安排 / 会议审核历史
--   按钮（19）：与 MeetingBookingPermissions / MeetingApplicationPermissions /
--               MeetingArrangementPermissions / MeetingReviewPermissions 常量一一对应
--               （合计 23 个权限码，含页面 list 权限）
--     * 会议预约：6050-6057（booking:list 为页面权限；query/add/edit/submit/review/cancel/complete）
--     * 会议申请：6060-6067（application:list 为页面权限；query/add/edit/submit/review/arrange/cancel）
--     * 会议安排：6070-6075（arrangement:list 为页面权限；query/add/edit/confirm/reject）
--     * 会议审核历史：6080（只读页面，review:list 为页面权限，无按钮）
--   菜单 ID 段：6050-6089
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6050 AND 6089;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6050 AND 6089;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6050 AS menu_id, '会议预约' AS menu_name, 97 AS order_num,
           'meeting-booking' AS path, 'gad/meeting/booking/index' AS component,
           'gad:meeting:booking:list' AS perms, 'GAD-04.7 会议预约' AS remark
    UNION ALL SELECT 6060, '会议申请', 98, 'meeting-application', 'gad/meeting/application/index',
           'gad:meeting:application:list', 'GAD-04.8 会议申请'
    UNION ALL SELECT 6070, '会议安排', 99, 'meeting-arrangement', 'gad/meeting/arrangement/index',
           'gad:meeting:arrangement:list', 'GAD-04.9 会议安排'
    UNION ALL SELECT 6080, '会议审核历史', 100, 'meeting-review-history', 'gad/meeting/review-history/index',
           'gad:meeting:review:list', 'GAD-04.10 会议人工审核历史'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-04 会议管理'
FROM (
    SELECT 6051 AS menu_id, '会议预约查询' AS menu_name, 6050 AS parent_id, 1 AS order_num, 'gad:meeting:booking:query' AS perms
    UNION ALL SELECT 6052, '会议预约新增', 6050, 2, 'gad:meeting:booking:add'
    UNION ALL SELECT 6053, '会议预约修改', 6050, 3, 'gad:meeting:booking:edit'
    UNION ALL SELECT 6054, '会议预约提交', 6050, 4, 'gad:meeting:booking:submit'
    UNION ALL SELECT 6055, '会议预约审核', 6050, 5, 'gad:meeting:booking:review'
    UNION ALL SELECT 6056, '会议预约取消', 6050, 6, 'gad:meeting:booking:cancel'
    UNION ALL SELECT 6057, '会议预约完成', 6050, 7, 'gad:meeting:booking:complete'
    UNION ALL SELECT 6061, '会议申请查询', 6060, 1, 'gad:meeting:application:query'
    UNION ALL SELECT 6062, '会议申请新增', 6060, 2, 'gad:meeting:application:add'
    UNION ALL SELECT 6063, '会议申请修改', 6060, 3, 'gad:meeting:application:edit'
    UNION ALL SELECT 6064, '会议申请提交', 6060, 4, 'gad:meeting:application:submit'
    UNION ALL SELECT 6065, '会议申请审核', 6060, 5, 'gad:meeting:application:review'
    UNION ALL SELECT 6066, '会议申请安排', 6060, 6, 'gad:meeting:application:arrange'
    UNION ALL SELECT 6067, '会议申请取消', 6060, 7, 'gad:meeting:application:cancel'
    UNION ALL SELECT 6071, '会议安排查询', 6070, 1, 'gad:meeting:arrangement:query'
    UNION ALL SELECT 6072, '会议安排新增', 6070, 2, 'gad:meeting:arrangement:add'
    UNION ALL SELECT 6073, '会议安排修改', 6070, 3, 'gad:meeting:arrangement:edit'
    UNION ALL SELECT 6074, '会议安排确认', 6070, 4, 'gad:meeting:arrangement:confirm'
    UNION ALL SELECT 6075, '会议安排驳回', 6070, 5, 'gad:meeting:arrangement:reject'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6050 AND 6089
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6050 AND 6089) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6050 AND 6089) AS grants_added;
