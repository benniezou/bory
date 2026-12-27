-- ============================================================
-- GAD-04 会议管理 批次5E：会议纪要 / 会议决议 / 会议费用登记 / 会议费用归集交接 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：会议纪要 / 会议决议事项 / 会议费用登记 / 会议费用归集交接
--   按钮（30）：与 MeetingMinutesPermissions / MeetingResolutionPermissions /
--               MeetingExpensePermissions / MeetingExpenseSyncPermissions 常量一一对应
--               （合计 34 个权限码，含页面 list 权限）
--     * 会议纪要（GAD-04.15）：6200-6207（minutes:list 为页面权限；query/add/edit/confirm/publish/archive/version）
--     * 会议决议事项（GAD-04.16）：6208-6216（resolution:list 为页面权限；query/add/edit/track/complete/overdue/cancel/tracking）
--     * 会议费用登记（GAD-04.17）：6217-6225（expense:list 为页面权限；query/add/edit/submit/confirm/reject/cancel/line）
--     * 会议费用归集交接（GAD-04.18）：6226-6233（expense-sync:list 为页面权限；query/trigger/retry/success/fail/reverse/check）
--   菜单 ID 段：6200-6249（本批占用 6200-6233）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6200 AND 6249;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6200 AND 6249;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6200 AS menu_id, '会议纪要' AS menu_name, 110 AS order_num,
           'meeting-minutes' AS path, 'gad/meeting/minutes/index' AS component,
           'gad:meeting:minutes:list' AS perms, 'GAD-04.15 会议纪要' AS remark
    UNION ALL SELECT 6208, '会议决议事项', 111, 'meeting-resolution', 'gad/meeting/resolution/index',
           'gad:meeting:resolution:list', 'GAD-04.16 会议决议事项'
    UNION ALL SELECT 6217, '会议费用登记', 112, 'meeting-expense', 'gad/meeting/expense/index',
           'gad:meeting:expense:list', 'GAD-04.17 会议费用登记'
    UNION ALL SELECT 6226, '会议费用归集交接', 113, 'meeting-expense-sync', 'gad/meeting/expense-sync/index',
           'gad:meeting:expense-sync:list', 'GAD-04.18 会议费用归集交接'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-04 会议管理'
FROM (
    SELECT 6201 AS menu_id, '会议纪要查询' AS menu_name, 6200 AS parent_id, 1 AS order_num, 'gad:meeting:minutes:query' AS perms
    UNION ALL SELECT 6202, '会议纪要新增', 6200, 2, 'gad:meeting:minutes:add'
    UNION ALL SELECT 6203, '会议纪要修改', 6200, 3, 'gad:meeting:minutes:edit'
    UNION ALL SELECT 6204, '会议纪要确认', 6200, 4, 'gad:meeting:minutes:confirm'
    UNION ALL SELECT 6205, '会议纪要发布', 6200, 5, 'gad:meeting:minutes:publish'
    UNION ALL SELECT 6206, '会议纪要归档', 6200, 6, 'gad:meeting:minutes:archive'
    UNION ALL SELECT 6207, '会议纪要版本历史', 6200, 7, 'gad:meeting:minutes:version'
    UNION ALL SELECT 6209, '会议决议事项查询', 6208, 1, 'gad:meeting:resolution:query'
    UNION ALL SELECT 6210, '会议决议事项新增', 6208, 2, 'gad:meeting:resolution:add'
    UNION ALL SELECT 6211, '会议决议事项修改', 6208, 3, 'gad:meeting:resolution:edit'
    UNION ALL SELECT 6212, '会议决议事项进度跟踪', 6208, 4, 'gad:meeting:resolution:track'
    UNION ALL SELECT 6213, '会议决议事项完成确认', 6208, 5, 'gad:meeting:resolution:complete'
    UNION ALL SELECT 6214, '会议决议事项标记逾期', 6208, 6, 'gad:meeting:resolution:overdue'
    UNION ALL SELECT 6215, '会议决议事项取消', 6208, 7, 'gad:meeting:resolution:cancel'
    UNION ALL SELECT 6216, '会议决议事项跟踪历史', 6208, 8, 'gad:meeting:resolution:tracking'
    UNION ALL SELECT 6218, '会议费用登记查询', 6217, 1, 'gad:meeting:expense:query'
    UNION ALL SELECT 6219, '会议费用登记新增', 6217, 2, 'gad:meeting:expense:add'
    UNION ALL SELECT 6220, '会议费用登记修改', 6217, 3, 'gad:meeting:expense:edit'
    UNION ALL SELECT 6221, '会议费用登记提交', 6217, 4, 'gad:meeting:expense:submit'
    UNION ALL SELECT 6222, '会议费用登记确认', 6217, 5, 'gad:meeting:expense:confirm'
    UNION ALL SELECT 6223, '会议费用登记驳回', 6217, 6, 'gad:meeting:expense:reject'
    UNION ALL SELECT 6224, '会议费用登记取消', 6217, 7, 'gad:meeting:expense:cancel'
    UNION ALL SELECT 6225, '会议费用明细维护', 6217, 8, 'gad:meeting:expense:line'
    UNION ALL SELECT 6227, '会议费用归集交接查询', 6226, 1, 'gad:meeting:expense-sync:query'
    UNION ALL SELECT 6228, '会议费用归集发起', 6226, 2, 'gad:meeting:expense-sync:trigger'
    UNION ALL SELECT 6229, '会议费用归集重试', 6226, 3, 'gad:meeting:expense-sync:retry'
    UNION ALL SELECT 6230, '会议费用归集成功回写', 6226, 4, 'gad:meeting:expense-sync:success'
    UNION ALL SELECT 6231, '会议费用归集失败回写', 6226, 5, 'gad:meeting:expense-sync:fail'
    UNION ALL SELECT 6232, '会议费用归集冲销', 6226, 6, 'gad:meeting:expense-sync:reverse'
    UNION ALL SELECT 6233, '会议费用归集对账', 6226, 7, 'gad:meeting:expense-sync:check'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6200 AND 6249
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6200 AND 6249) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6200 AND 6249) AS grants_added;
