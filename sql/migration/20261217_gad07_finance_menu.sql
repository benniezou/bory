-- ============================================================
-- GAD-07 员工餐厅 批次7C：餐厅日常费用、费用归集交接、营业日统计快照 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（3）：餐厅日常费用 / 餐厅费用归集交接 / 餐厅营业日统计
--   按钮（14）：与 CanteenExpensePermissions / CanteenExpenseSyncPermissions /
--              CanteenDailyStatisticsPermissions 常量一一对应（合计 17 个权限码，含页面 list 权限）
--     * 餐厅日常费用：7000-7005（expense:list 为页面权限；query/add/edit/confirm/cancel）
--     * 餐厅费用归集交接：7010-7016（expense-sync:list 为页面权限；query/check/collect/mark-success/mark-failed/reverse）
--     * 餐厅营业日统计：7020-7023（daily-statistics:list 为页面权限；query/detail/generate）
--   菜单 ID 段：7000-7099
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7000 AND 7099;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7000 AND 7099;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7000 AS menu_id, '餐厅日常费用' AS menu_name, 187 AS order_num,
           'canteen-expense' AS path, 'gad/canteen/finance/expense/index' AS component,
           'gad:canteen:expense:list' AS perms, 'GAD-07.3 餐厅日常费用与统计' AS remark
    UNION ALL SELECT 7010, '餐厅费用归集交接', 188, 'canteen-expense-sync',
           'gad/canteen/finance/expense-sync/index',
           'gad:canteen:expense-sync:list', 'GAD-07.3 餐厅日常费用与统计'
    UNION ALL SELECT 7020, '餐厅营业日统计', 189, 'canteen-daily-statistics',
           'gad/canteen/finance/daily-statistics/index',
           'gad:canteen:daily-statistics:list', 'GAD-07.3 餐厅日常费用与统计'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-07 员工餐厅管理'
FROM (
    SELECT 7001 AS menu_id, '餐厅日常费用查询' AS menu_name, 7000 AS parent_id, 1 AS order_num, 'gad:canteen:expense:query' AS perms
    UNION ALL SELECT 7002, '餐厅日常费用新增', 7000, 2, 'gad:canteen:expense:add'
    UNION ALL SELECT 7003, '餐厅日常费用修改', 7000, 3, 'gad:canteen:expense:edit'
    UNION ALL SELECT 7004, '餐厅日常费用确认', 7000, 4, 'gad:canteen:expense:confirm'
    UNION ALL SELECT 7005, '餐厅日常费用作废', 7000, 5, 'gad:canteen:expense:cancel'
    UNION ALL SELECT 7011, '餐厅费用归集交接查询', 7010, 1, 'gad:canteen:expense-sync:query'
    UNION ALL SELECT 7012, '餐厅费用归集对账', 7010, 2, 'gad:canteen:expense-sync:check'
    UNION ALL SELECT 7013, '餐厅费用发起归集', 7010, 3, 'gad:canteen:expense-sync:collect'
    UNION ALL SELECT 7014, '餐厅费用归集成功回写', 7010, 4, 'gad:canteen:expense-sync:mark-success'
    UNION ALL SELECT 7015, '餐厅费用归集失败回写', 7010, 5, 'gad:canteen:expense-sync:mark-failed'
    UNION ALL SELECT 7016, '餐厅费用归集冲销', 7010, 6, 'gad:canteen:expense-sync:reverse'
    UNION ALL SELECT 7021, '餐厅营业日统计查询', 7020, 1, 'gad:canteen:daily-statistics:query'
    UNION ALL SELECT 7022, '餐厅营业日统计明细', 7020, 2, 'gad:canteen:daily-statistics:detail'
    UNION ALL SELECT 7023, '餐厅营业日统计生成', 7020, 3, 'gad:canteen:daily-statistics:generate'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7000 AND 7099
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7000 AND 7099) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7000 AND 7099) AS grants_added;
