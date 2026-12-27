-- ============================================================
-- GAD-11 行政报表中心 批次9B：用户查询方案、报表运行记录、运行结果文件、导出任务、定时运行计划、报表订阅、订阅发送记录 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（7）：用户查询方案 / 报表运行记录 / 运行结果文件 / 报表导出任务 / 报表定时计划 / 报表订阅 / 订阅发送记录
--   按钮（34）：与 ReportQueryProfilePermissions / ReportRunPermissions /
--               ReportRunFilePermissions / ReportExportTaskPermissions /
--               ReportSchedulePermissions / ReportSubscriptionPermissions /
--               ReportSubscriptionDeliveryPermissions 常量一一对应
--               （合计 41 个权限码，含页面 list 权限）
--     * 用户查询方案：7500-7505（query-profile:list 为页面权限；query/add/edit/default/status）
--     * 报表运行记录：7510-7516（run:list 为页面权限；query/add/start/complete/fail/cancel）
--     * 运行结果文件：7520-7523（run-file:list 为页面权限；query/add/invalidate）
--     * 报表导出任务：7530-7537（export-task:list 为页面权限；query/add/start/complete/fail/cancel/expire）
--     * 报表定时计划：7540-7544（schedule:list 为页面权限；query/add/edit/status）
--     * 报表订阅：7550-7554（subscription:list 为页面权限；query/add/edit/status）
--     * 订阅发送记录：7560-7565（subscription-delivery:list 为页面权限；query/add/send/complete/fail）
--   菜单 ID 段：7500-7599（本批实际使用 7500-7565）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7500 AND 7599;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7500 AND 7599;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7500 AS menu_id, '用户查询方案' AS menu_name, 219 AS order_num,
           'report-query-profile' AS path, 'gad/report/run/query-profile/index' AS component,
           'gad:report:query-profile:list' AS perms, 'GAD-11 批次9B 行政报表用户查询方案' AS remark
    UNION ALL SELECT 7510, '报表运行记录', 220, 'report-run', 'gad/report/run/run/index',
           'gad:report:run:list', 'GAD-11 批次9B 行政报表运行记录'
    UNION ALL SELECT 7520, '运行结果文件', 221, 'report-run-file', 'gad/report/run/run-file/index',
           'gad:report:run-file:list', 'GAD-11 批次9B 行政报表运行结果文件'
    UNION ALL SELECT 7530, '报表导出任务', 222, 'report-export-task', 'gad/report/run/export-task/index',
           'gad:report:export-task:list', 'GAD-11 批次9B 行政报表导出任务'
    UNION ALL SELECT 7540, '报表定时计划', 223, 'report-schedule', 'gad/report/run/schedule/index',
           'gad:report:schedule:list', 'GAD-11 批次9B 行政报表定时运行计划'
    UNION ALL SELECT 7550, '报表订阅', 224, 'report-subscription', 'gad/report/subscribe/subscription/index',
           'gad:report:subscription:list', 'GAD-11 批次9B 行政报表订阅'
    UNION ALL SELECT 7560, '订阅发送记录', 225, 'report-subscription-delivery',
           'gad/report/subscribe/subscription-delivery/index',
           'gad:report:subscription-delivery:list', 'GAD-11 批次9B 行政报表订阅发送记录'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-11 行政报表中心'
FROM (
    SELECT 7501 AS menu_id, '用户查询方案查询' AS menu_name, 7500 AS parent_id, 1 AS order_num, 'gad:report:query-profile:query' AS perms
    UNION ALL SELECT 7502, '用户查询方案新增', 7500, 2, 'gad:report:query-profile:add'
    UNION ALL SELECT 7503, '用户查询方案修改', 7500, 3, 'gad:report:query-profile:edit'
    UNION ALL SELECT 7504, '用户查询方案设为默认', 7500, 4, 'gad:report:query-profile:default'
    UNION ALL SELECT 7505, '用户查询方案状态变更', 7500, 5, 'gad:report:query-profile:status'
    UNION ALL SELECT 7511, '报表运行记录查询', 7510, 1, 'gad:report:run:query'
    UNION ALL SELECT 7512, '报表运行记录新增', 7510, 2, 'gad:report:run:add'
    UNION ALL SELECT 7513, '报表运行开始', 7510, 3, 'gad:report:run:start'
    UNION ALL SELECT 7514, '报表运行完成', 7510, 4, 'gad:report:run:complete'
    UNION ALL SELECT 7515, '报表运行失败', 7510, 5, 'gad:report:run:fail'
    UNION ALL SELECT 7516, '报表运行取消', 7510, 6, 'gad:report:run:cancel'
    UNION ALL SELECT 7521, '运行结果文件查询', 7520, 1, 'gad:report:run-file:query'
    UNION ALL SELECT 7522, '运行结果文件绑定', 7520, 2, 'gad:report:run-file:add'
    UNION ALL SELECT 7523, '运行结果文件停用', 7520, 3, 'gad:report:run-file:invalidate'
    UNION ALL SELECT 7531, '报表导出任务查询', 7530, 1, 'gad:report:export-task:query'
    UNION ALL SELECT 7532, '报表导出任务新增', 7530, 2, 'gad:report:export-task:add'
    UNION ALL SELECT 7533, '报表导出任务开始', 7530, 3, 'gad:report:export-task:start'
    UNION ALL SELECT 7534, '报表导出任务完成', 7530, 4, 'gad:report:export-task:complete'
    UNION ALL SELECT 7535, '报表导出任务失败', 7530, 5, 'gad:report:export-task:fail'
    UNION ALL SELECT 7536, '报表导出任务取消', 7530, 6, 'gad:report:export-task:cancel'
    UNION ALL SELECT 7537, '报表导出任务过期', 7530, 7, 'gad:report:export-task:expire'
    UNION ALL SELECT 7541, '报表定时计划查询', 7540, 1, 'gad:report:schedule:query'
    UNION ALL SELECT 7542, '报表定时计划新增', 7540, 2, 'gad:report:schedule:add'
    UNION ALL SELECT 7543, '报表定时计划修改', 7540, 3, 'gad:report:schedule:edit'
    UNION ALL SELECT 7544, '报表定时计划状态变更', 7540, 4, 'gad:report:schedule:status'
    UNION ALL SELECT 7551, '报表订阅查询', 7550, 1, 'gad:report:subscription:query'
    UNION ALL SELECT 7552, '报表订阅新增', 7550, 2, 'gad:report:subscription:add'
    UNION ALL SELECT 7553, '报表订阅修改', 7550, 3, 'gad:report:subscription:edit'
    UNION ALL SELECT 7554, '报表订阅状态变更', 7550, 4, 'gad:report:subscription:status'
    UNION ALL SELECT 7561, '订阅发送记录查询', 7560, 1, 'gad:report:subscription-delivery:query'
    UNION ALL SELECT 7562, '订阅发送记录新增', 7560, 2, 'gad:report:subscription-delivery:add'
    UNION ALL SELECT 7563, '订阅发送执行', 7560, 3, 'gad:report:subscription-delivery:send'
    UNION ALL SELECT 7564, '订阅发送完成', 7560, 4, 'gad:report:subscription-delivery:complete'
    UNION ALL SELECT 7565, '订阅发送失败', 7560, 5, 'gad:report:subscription-delivery:fail'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7500 AND 7599
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7500 AND 7599) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7500 AND 7599) AS grants_added;
