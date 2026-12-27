-- ============================================================
-- GAD-10 行政费用管理 批次8A：费用分类、政策、预算期间、费用单、费用明细、费用调整冲销 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（6）：费用分类 / 费用政策 / 预算期间 / 费用单 / 费用明细 / 费用调整冲销
--   按钮（34）：与 ExpenseCategoryPermissions / ExpensePolicyPermissions /
--               ExpenseBudgetPeriodPermissions / ExpenseBillPermissions /
--               ExpenseBillLinePermissions / ExpenseAdjustmentPermissions 常量一一对应
--               （合计 40 个权限码，含页面 list 权限）
--     * 费用分类：7100-7104（category:list 为页面权限；query/add/edit/status）
--     * 费用政策：7105-7110（policy:list 为页面权限；query/add/edit/status/version）
--     * 预算期间：7111-7115（budget-period:list 为页面权限；query/add/edit/status）
--     * 费用单：7116-7126（bill:list 为页面权限；query/add/edit/submit/approve/reject/return/cancel/post/close）
--     * 费用明细：7127-7132（bill-line:list 为页面权限；query/add/edit/delete/replace）
--     * 费用调整冲销：7133-7139（adjustment:list 为页面权限；query/add/edit/confirm/post/cancel）
--   菜单 ID 段：7100-7139
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7100 AND 7139;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7100 AND 7139;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7100 AS menu_id, '费用分类' AS menu_name, 192 AS order_num,
           'expense-category' AS path, 'gad/expense/base/category/index' AS component,
           'gad:expense:category:list' AS perms, 'GAD-10 批次8A 行政费用分类' AS remark
    UNION ALL SELECT 7105, '费用政策', 193, 'expense-policy', 'gad/expense/base/policy/index',
           'gad:expense:policy:list', 'GAD-10 批次8A 行政费用管理政策'
    UNION ALL SELECT 7111, '预算期间', 194, 'expense-budget-period', 'gad/expense/base/budget-period/index',
           'gad:expense:budget-period:list', 'GAD-10 批次8A 行政费用预算期间'
    UNION ALL SELECT 7116, '费用单', 195, 'expense-bill', 'gad/expense/bill/bill/index',
           'gad:expense:bill:list', 'GAD-10 批次8A 行政费用单'
    UNION ALL SELECT 7127, '费用明细', 196, 'expense-bill-line', 'gad/expense/bill/bill-line/index',
           'gad:expense:bill-line:list', 'GAD-10 批次8A 行政费用明细'
    UNION ALL SELECT 7133, '费用调整冲销', 197, 'expense-adjustment', 'gad/expense/bill/adjustment/index',
           'gad:expense:adjustment:list', 'GAD-10 批次8A 行政费用调整及冲销'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-10 行政费用管理'
FROM (
    SELECT 7101 AS menu_id, '费用分类查询' AS menu_name, 7100 AS parent_id, 1 AS order_num, 'gad:expense:category:query' AS perms
    UNION ALL SELECT 7102, '费用分类新增', 7100, 2, 'gad:expense:category:add'
    UNION ALL SELECT 7103, '费用分类修改', 7100, 3, 'gad:expense:category:edit'
    UNION ALL SELECT 7104, '费用分类状态变更', 7100, 4, 'gad:expense:category:status'
    UNION ALL SELECT 7106, '费用政策查询', 7105, 1, 'gad:expense:policy:query'
    UNION ALL SELECT 7107, '费用政策新增', 7105, 2, 'gad:expense:policy:add'
    UNION ALL SELECT 7108, '费用政策修改', 7105, 3, 'gad:expense:policy:edit'
    UNION ALL SELECT 7109, '费用政策状态变更', 7105, 4, 'gad:expense:policy:status'
    UNION ALL SELECT 7110, '费用政策新版本', 7105, 5, 'gad:expense:policy:version'
    UNION ALL SELECT 7112, '预算期间查询', 7111, 1, 'gad:expense:budget-period:query'
    UNION ALL SELECT 7113, '预算期间新增', 7111, 2, 'gad:expense:budget-period:add'
    UNION ALL SELECT 7114, '预算期间修改', 7111, 3, 'gad:expense:budget-period:edit'
    UNION ALL SELECT 7115, '预算期间状态变更', 7111, 4, 'gad:expense:budget-period:status'
    UNION ALL SELECT 7117, '费用单查询', 7116, 1, 'gad:expense:bill:query'
    UNION ALL SELECT 7118, '费用单新增', 7116, 2, 'gad:expense:bill:add'
    UNION ALL SELECT 7119, '费用单修改', 7116, 3, 'gad:expense:bill:edit'
    UNION ALL SELECT 7120, '费用单提交', 7116, 4, 'gad:expense:bill:submit'
    UNION ALL SELECT 7121, '费用单审核通过', 7116, 5, 'gad:expense:bill:approve'
    UNION ALL SELECT 7122, '费用单驳回', 7116, 6, 'gad:expense:bill:reject'
    UNION ALL SELECT 7123, '费用单退回', 7116, 7, 'gad:expense:bill:return'
    UNION ALL SELECT 7124, '费用单作废', 7116, 8, 'gad:expense:bill:cancel'
    UNION ALL SELECT 7125, '费用单过账', 7116, 9, 'gad:expense:bill:post'
    UNION ALL SELECT 7126, '费用单关闭', 7116, 10, 'gad:expense:bill:close'
    UNION ALL SELECT 7128, '费用明细查询', 7127, 1, 'gad:expense:bill-line:query'
    UNION ALL SELECT 7129, '费用明细新增', 7127, 2, 'gad:expense:bill-line:add'
    UNION ALL SELECT 7130, '费用明细修改', 7127, 3, 'gad:expense:bill-line:edit'
    UNION ALL SELECT 7131, '费用明细删除', 7127, 4, 'gad:expense:bill-line:delete'
    UNION ALL SELECT 7132, '费用明细整体替换', 7127, 5, 'gad:expense:bill-line:replace'
    UNION ALL SELECT 7134, '费用调整查询', 7133, 1, 'gad:expense:adjustment:query'
    UNION ALL SELECT 7135, '费用调整新增', 7133, 2, 'gad:expense:adjustment:add'
    UNION ALL SELECT 7136, '费用调整修改', 7133, 3, 'gad:expense:adjustment:edit'
    UNION ALL SELECT 7137, '费用调整确认', 7133, 4, 'gad:expense:adjustment:confirm'
    UNION ALL SELECT 7138, '费用调整过账', 7133, 5, 'gad:expense:adjustment:post'
    UNION ALL SELECT 7139, '费用调整取消', 7133, 6, 'gad:expense:adjustment:cancel'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7100 AND 7139
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7100 AND 7139) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7100 AND 7139) AS grants_added;
