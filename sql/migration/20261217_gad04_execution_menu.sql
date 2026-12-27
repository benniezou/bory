-- ============================================================
-- GAD-04 会议管理 批次5D：会议服务申请 / 会议服务执行 / 会议执行日志 / 会议现场异常 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：会议服务申请 / 会议服务执行 / 会议执行日志 / 会议现场异常
--   按钮（30）：与 MeetingServiceRequestPermissions / MeetingServiceExecutionPermissions /
--               MeetingExecutionLogPermissions / MeetingExceptionPermissions 常量一一对应
--               （合计 34 个权限码，含页面 list 权限）
--     * 会议服务申请：6150-6160（service-request:list 为页面权限；query/add/edit/submit/confirm/reject/assign/process/complete/cancel）
--     * 会议服务执行：6161-6165（service-execution:list 为页面权限；query/add/complete/accept）
--     * 会议执行日志：6166-6176（execution-log:list 为页面权限；query/start/pause/resume/end/postpone/cancel/extend/exception/record）
--     * 会议现场异常：6177-6183（exception:list 为页面权限；query/add/edit/assign/resolve/verify）
--   菜单 ID 段：6150-6199
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6150 AND 6199;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6150 AND 6199;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6150 AS menu_id, '会议服务申请' AS menu_name, 106 AS order_num,
           'meeting-service-request' AS path, 'gad/meeting/service-request/index' AS component,
           'gad:meeting:service-request:list' AS perms, 'GAD-04.11 会议服务申请' AS remark
    UNION ALL SELECT 6161, '会议服务执行', 107, 'meeting-service-execution', 'gad/meeting/service-execution/index',
           'gad:meeting:service-execution:list', 'GAD-04.12 会议服务执行记录'
    UNION ALL SELECT 6166, '会议执行日志', 108, 'meeting-execution-log', 'gad/meeting/execution-log/index',
           'gad:meeting:execution-log:list', 'GAD-04.13 会议执行日志'
    UNION ALL SELECT 6177, '会议现场异常', 109, 'meeting-exception', 'gad/meeting/exception/index',
           'gad:meeting:exception:list', 'GAD-04.14 会议现场异常'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-04 会议管理'
FROM (
    SELECT 6151 AS menu_id, '会议服务申请查询' AS menu_name, 6150 AS parent_id, 1 AS order_num, 'gad:meeting:service-request:query' AS perms
    UNION ALL SELECT 6152, '会议服务申请新增', 6150, 2, 'gad:meeting:service-request:add'
    UNION ALL SELECT 6153, '会议服务申请修改', 6150, 3, 'gad:meeting:service-request:edit'
    UNION ALL SELECT 6154, '会议服务申请提交', 6150, 4, 'gad:meeting:service-request:submit'
    UNION ALL SELECT 6155, '会议服务申请确认', 6150, 5, 'gad:meeting:service-request:confirm'
    UNION ALL SELECT 6156, '会议服务申请驳回', 6150, 6, 'gad:meeting:service-request:reject'
    UNION ALL SELECT 6157, '会议服务申请指派', 6150, 7, 'gad:meeting:service-request:assign'
    UNION ALL SELECT 6158, '会议服务申请处理', 6150, 8, 'gad:meeting:service-request:process'
    UNION ALL SELECT 6159, '会议服务申请完成', 6150, 9, 'gad:meeting:service-request:complete'
    UNION ALL SELECT 6160, '会议服务申请取消', 6150, 10, 'gad:meeting:service-request:cancel'
    UNION ALL SELECT 6162, '会议服务执行查询', 6161, 1, 'gad:meeting:service-execution:query'
    UNION ALL SELECT 6163, '会议服务执行新增', 6161, 2, 'gad:meeting:service-execution:add'
    UNION ALL SELECT 6164, '会议服务执行完成', 6161, 3, 'gad:meeting:service-execution:complete'
    UNION ALL SELECT 6165, '会议服务执行验收', 6161, 4, 'gad:meeting:service-execution:accept'
    UNION ALL SELECT 6167, '会议执行日志查询', 6166, 1, 'gad:meeting:execution-log:query'
    UNION ALL SELECT 6168, '会议开始', 6166, 2, 'gad:meeting:execution-log:start'
    UNION ALL SELECT 6169, '会议暂停', 6166, 3, 'gad:meeting:execution-log:pause'
    UNION ALL SELECT 6170, '会议恢复', 6166, 4, 'gad:meeting:execution-log:resume'
    UNION ALL SELECT 6171, '会议结束', 6166, 5, 'gad:meeting:execution-log:end'
    UNION ALL SELECT 6172, '会议延期', 6166, 6, 'gad:meeting:execution-log:postpone'
    UNION ALL SELECT 6173, '会议取消', 6166, 7, 'gad:meeting:execution-log:cancel'
    UNION ALL SELECT 6174, '会议延长', 6166, 8, 'gad:meeting:execution-log:extend'
    UNION ALL SELECT 6175, '会议异常登记', 6166, 9, 'gad:meeting:execution-log:exception'
    UNION ALL SELECT 6176, '会议日志登记', 6166, 10, 'gad:meeting:execution-log:record'
    UNION ALL SELECT 6178, '会议现场异常查询', 6177, 1, 'gad:meeting:exception:query'
    UNION ALL SELECT 6179, '会议现场异常新增', 6177, 2, 'gad:meeting:exception:add'
    UNION ALL SELECT 6180, '会议现场异常修改', 6177, 3, 'gad:meeting:exception:edit'
    UNION ALL SELECT 6181, '会议现场异常指派', 6177, 4, 'gad:meeting:exception:assign'
    UNION ALL SELECT 6182, '会议现场异常解决', 6177, 5, 'gad:meeting:exception:resolve'
    UNION ALL SELECT 6183, '会议现场异常复核关闭', 6177, 6, 'gad:meeting:exception:verify'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6150 AND 6199
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6150 AND 6199) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6150 AND 6199) AS grants_added;
