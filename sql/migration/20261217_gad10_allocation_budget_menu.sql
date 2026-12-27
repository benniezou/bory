-- ============================================================
-- GAD-10 行政费用管理 批次8B：费用分摊规则、费用分摊单、费用分摊明细、行政费用预算、预算调整、预算流水菜单与权限种子
--   父目录：4653（行政管理）
--   页面（6）：费用分摊规则 / 费用分摊单 / 费用分摊明细 / 行政费用预算 / 预算调整 / 预算流水
--   按钮（30）：与 ExpenseAllocationRulePermissions / ExpenseAllocationPermissions /
--               ExpenseAllocationLinePermissions / ExpenseBudgetPermissions /
--               ExpenseBudgetAdjustmentPermissions / ExpenseBudgetTransactionPermissions 常量一一对应
--               （合计 36 个权限码，含页面 list 权限）
--     * 费用分摊规则：7200-7206（allocation-rule:list 为页面权限；query/add/edit/status/version/preview）
--     * 费用分摊单：7210-7217（allocation:list 为页面权限；query/add/edit/confirm/cancel/validate/recalc）
--     * 费用分摊明细：7220-7225（allocation-line:list 为页面权限；query/add/edit/delete/replace）
--     * 行政费用预算：7230-7235（budget:list 为页面权限；query/add/edit/status/recalc）
--     * 预算调整：7240-7245（budget-adjustment:list 为页面权限；query/add/edit/confirm/cancel）
--     * 预算流水：7250-7252（budget-transaction:list 为页面权限；query/add）
--   菜单 ID 段：7200-7252（区间内共 36 行，无重复 menu_id/perms）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7200 AND 7252;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7200 AND 7252;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7200 AS menu_id, '费用分摊规则' AS menu_name, 199 AS order_num,
           'expense-allocation-rule' AS path, 'gad/expense/allocation/rule/index' AS component,
           'gad:expense:allocation-rule:list' AS perms, 'GAD-10 批次8B 行政费用分摊规则' AS remark
    UNION ALL SELECT 7210, '费用分摊单', 200, 'expense-allocation',
           'gad/expense/allocation/allocation/index',
           'gad:expense:allocation:list', 'GAD-10 批次8B 行政费用分摊单'
    UNION ALL SELECT 7220, '费用分摊明细', 201, 'expense-allocation-line',
           'gad/expense/allocation/line/index',
           'gad:expense:allocation-line:list', 'GAD-10 批次8B 行政费用分摊明细'
    UNION ALL SELECT 7230, '行政费用预算', 202, 'expense-budget',
           'gad/expense/budget/budget/index',
           'gad:expense:budget:list', 'GAD-10 批次8B 行政费用预算'
    UNION ALL SELECT 7240, '预算调整', 203, 'expense-budget-adjustment',
           'gad/expense/budget/adjustment/index',
           'gad:expense:budget-adjustment:list', 'GAD-10 批次8B 行政费用预算调整'
    UNION ALL SELECT 7250, '预算流水', 204, 'expense-budget-transaction',
           'gad/expense/budget/transaction/index',
           'gad:expense:budget-transaction:list', 'GAD-10 批次8B 行政费用预算流水'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-10 行政费用管理'
FROM (
    SELECT 7201 AS menu_id, '分摊规则查询' AS menu_name, 7200 AS parent_id, 1 AS order_num, 'gad:expense:allocation-rule:query' AS perms
    UNION ALL SELECT 7202, '分摊规则新增', 7200, 2, 'gad:expense:allocation-rule:add'
    UNION ALL SELECT 7203, '分摊规则修改', 7200, 3, 'gad:expense:allocation-rule:edit'
    UNION ALL SELECT 7204, '分摊规则状态变更', 7200, 4, 'gad:expense:allocation-rule:status'
    UNION ALL SELECT 7205, '分摊规则升级版本', 7200, 5, 'gad:expense:allocation-rule:version'
    UNION ALL SELECT 7206, '分摊规则试算预览', 7200, 6, 'gad:expense:allocation-rule:preview'
    UNION ALL SELECT 7211, '分摊单查询', 7210, 1, 'gad:expense:allocation:query'
    UNION ALL SELECT 7212, '分摊单新增', 7210, 2, 'gad:expense:allocation:add'
    UNION ALL SELECT 7213, '分摊单修改', 7210, 3, 'gad:expense:allocation:edit'
    UNION ALL SELECT 7214, '分摊单确认', 7210, 4, 'gad:expense:allocation:confirm'
    UNION ALL SELECT 7215, '分摊单取消', 7210, 5, 'gad:expense:allocation:cancel'
    UNION ALL SELECT 7216, '分摊单校验', 7210, 6, 'gad:expense:allocation:validate'
    UNION ALL SELECT 7217, '分摊单重算', 7210, 7, 'gad:expense:allocation:recalc'
    UNION ALL SELECT 7221, '分摊明细查询', 7220, 1, 'gad:expense:allocation-line:query'
    UNION ALL SELECT 7222, '分摊明细新增', 7220, 2, 'gad:expense:allocation-line:add'
    UNION ALL SELECT 7223, '分摊明细修改', 7220, 3, 'gad:expense:allocation-line:edit'
    UNION ALL SELECT 7224, '分摊明细删除', 7220, 4, 'gad:expense:allocation-line:delete'
    UNION ALL SELECT 7225, '分摊明细整体替换', 7220, 5, 'gad:expense:allocation-line:replace'
    UNION ALL SELECT 7231, '预算查询', 7230, 1, 'gad:expense:budget:query'
    UNION ALL SELECT 7232, '预算新增', 7230, 2, 'gad:expense:budget:add'
    UNION ALL SELECT 7233, '预算修改', 7230, 3, 'gad:expense:budget:edit'
    UNION ALL SELECT 7234, '预算状态变更', 7230, 4, 'gad:expense:budget:status'
    UNION ALL SELECT 7235, '预算重算', 7230, 5, 'gad:expense:budget:recalc'
    UNION ALL SELECT 7241, '预算调整查询', 7240, 1, 'gad:expense:budget-adjustment:query'
    UNION ALL SELECT 7242, '预算调整新增', 7240, 2, 'gad:expense:budget-adjustment:add'
    UNION ALL SELECT 7243, '预算调整修改', 7240, 3, 'gad:expense:budget-adjustment:edit'
    UNION ALL SELECT 7244, '预算调整确认', 7240, 4, 'gad:expense:budget-adjustment:confirm'
    UNION ALL SELECT 7245, '预算调整取消', 7240, 5, 'gad:expense:budget-adjustment:cancel'
    UNION ALL SELECT 7251, '预算流水查询', 7250, 1, 'gad:expense:budget-transaction:query'
    UNION ALL SELECT 7252, '预算流水新增', 7250, 2, 'gad:expense:budget-transaction:add'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7200 AND 7252
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7200 AND 7252) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7200 AND 7252) AS grants_added;
