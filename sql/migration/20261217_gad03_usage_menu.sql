-- ============================================================
-- GAD-03 办公资源管理 批次4D：共享预约 / 借用 / 维护 / 检查 / 异常 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（5）：资源预约 / 资源借用 / 资源维护 / 资源检查 / 资源异常
--   按钮（39）：与 ResourceBookingPermissions / ResourceLoanPermissions /
--               ResourceMaintenancePermissions / ResourceInspectionPermissions /
--               ResourceExceptionPermissions 常量一一对应（合计 44 个权限码，含页面 list 权限）
--     * 资源预约：5900-5910（booking:list 为页面权限；query/add/edit/submit/confirm/reject/checkin/checkout/cancel/noshow）
--     * 资源借用：5920-5929（loan:list 为页面权限；query/add/edit/submit/confirm/reject/return/overdue/cancel）
--     * 资源维护：5935-5944（maintenance:list 为页面权限；query/add/edit/line/plan/start/finish/accept/cancel）
--     * 资源检查：5950-5954（inspection:list 为页面权限；query/add/edit/cancel）
--     * 资源异常：5960-5967（exception:list 为页面权限；query/add/edit/assign/process/resolve/verify）
--   菜单 ID 段：5900-5967
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5900 AND 5967;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5900 AND 5967;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5900 AS menu_id, '资源预约' AS menu_name, 86 AS order_num,
           'resource-booking' AS path, 'gad/resource/booking/index' AS component,
           'gad:resource:booking:list' AS perms, 'GAD-03.5 资源共享预约' AS remark
    UNION ALL SELECT 5920, '资源借用', 87, 'resource-loan', 'gad/resource/loan/index',
           'gad:resource:loan:list', 'GAD-03.5 资源借用'
    UNION ALL SELECT 5935, '资源维护', 88, 'resource-maintenance', 'gad/resource/maintenance/index',
           'gad:resource:maintenance:list', 'GAD-03.5 资源维护'
    UNION ALL SELECT 5950, '资源检查', 89, 'resource-inspection', 'gad/resource/inspection/index',
           'gad:resource:inspection:list', 'GAD-03.5 资源检查'
    UNION ALL SELECT 5960, '资源异常', 90, 'resource-exception', 'gad/resource/exception/index',
           'gad:resource:exception:list', 'GAD-03.5 资源异常'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-03 办公资源管理'
FROM (
    SELECT 5901 AS menu_id, '预约查询' AS menu_name, 5900 AS parent_id, 1 AS order_num, 'gad:resource:booking:query' AS perms
    UNION ALL SELECT 5902, '预约新增', 5900, 2, 'gad:resource:booking:add'
    UNION ALL SELECT 5903, '预约修改', 5900, 3, 'gad:resource:booking:edit'
    UNION ALL SELECT 5904, '预约提交', 5900, 4, 'gad:resource:booking:submit'
    UNION ALL SELECT 5905, '预约确认', 5900, 5, 'gad:resource:booking:confirm'
    UNION ALL SELECT 5906, '预约驳回', 5900, 6, 'gad:resource:booking:reject'
    UNION ALL SELECT 5907, '预约签到', 5900, 7, 'gad:resource:booking:checkin'
    UNION ALL SELECT 5908, '预约签退', 5900, 8, 'gad:resource:booking:checkout'
    UNION ALL SELECT 5909, '预约取消', 5900, 9, 'gad:resource:booking:cancel'
    UNION ALL SELECT 5910, '预约爽约登记', 5900, 10, 'gad:resource:booking:noshow'
    UNION ALL SELECT 5921, '借用查询', 5920, 1, 'gad:resource:loan:query'
    UNION ALL SELECT 5922, '借用新增', 5920, 2, 'gad:resource:loan:add'
    UNION ALL SELECT 5923, '借用修改', 5920, 3, 'gad:resource:loan:edit'
    UNION ALL SELECT 5924, '借用提交', 5920, 4, 'gad:resource:loan:submit'
    UNION ALL SELECT 5925, '借出确认', 5920, 5, 'gad:resource:loan:confirm'
    UNION ALL SELECT 5926, '借用驳回', 5920, 6, 'gad:resource:loan:reject'
    UNION ALL SELECT 5927, '借用归还验收', 5920, 7, 'gad:resource:loan:return'
    UNION ALL SELECT 5928, '借用逾期标记', 5920, 8, 'gad:resource:loan:overdue'
    UNION ALL SELECT 5929, '借用取消', 5920, 9, 'gad:resource:loan:cancel'
    UNION ALL SELECT 5936, '维护查询', 5935, 1, 'gad:resource:maintenance:query'
    UNION ALL SELECT 5937, '维护新增', 5935, 2, 'gad:resource:maintenance:add'
    UNION ALL SELECT 5938, '维护修改', 5935, 3, 'gad:resource:maintenance:edit'
    UNION ALL SELECT 5939, '维护明细维护', 5935, 4, 'gad:resource:maintenance:line'
    UNION ALL SELECT 5940, '维护计划', 5935, 5, 'gad:resource:maintenance:plan'
    UNION ALL SELECT 5941, '维护开始', 5935, 6, 'gad:resource:maintenance:start'
    UNION ALL SELECT 5942, '维护完成', 5935, 7, 'gad:resource:maintenance:finish'
    UNION ALL SELECT 5943, '维护验收', 5935, 8, 'gad:resource:maintenance:accept'
    UNION ALL SELECT 5944, '维护取消', 5935, 9, 'gad:resource:maintenance:cancel'
    UNION ALL SELECT 5951, '检查查询', 5950, 1, 'gad:resource:inspection:query'
    UNION ALL SELECT 5952, '检查新增', 5950, 2, 'gad:resource:inspection:add'
    UNION ALL SELECT 5953, '检查修改', 5950, 3, 'gad:resource:inspection:edit'
    UNION ALL SELECT 5954, '检查取消', 5950, 4, 'gad:resource:inspection:cancel'
    UNION ALL SELECT 5961, '异常查询', 5960, 1, 'gad:resource:exception:query'
    UNION ALL SELECT 5962, '异常新增', 5960, 2, 'gad:resource:exception:add'
    UNION ALL SELECT 5963, '异常修改', 5960, 3, 'gad:resource:exception:edit'
    UNION ALL SELECT 5964, '异常分配', 5960, 4, 'gad:resource:exception:assign'
    UNION ALL SELECT 5965, '异常处理', 5960, 5, 'gad:resource:exception:process'
    UNION ALL SELECT 5966, '异常解决', 5960, 6, 'gad:resource:exception:resolve'
    UNION ALL SELECT 5967, '异常复核', 5960, 7, 'gad:resource:exception:verify'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5900 AND 5967
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5900 AND 5967) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5900 AND 5967) AS grants_added;
