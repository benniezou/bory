-- ============================================================
-- GAD-10 行政费用管理 批次8C：财务交接批次、财务交接批次明细、财务对账记录、
--   行政费用异常记录、行政费用附件关联菜单与权限种子
--   父目录：4653（行政管理）
--   页面（5）：财务交接批次 / 财务交接明细 / 财务对账 / 行政费用异常 / 费用附件关联
--   按钮（23）：与 ExpenseFinanceBatchPermissions / ExpenseFinanceBatchLinePermissions /
--               ExpenseReconciliationPermissions / ExpenseExceptionPermissions /
--               ExpenseFilePermissions 常量一一对应（合计 28 个权限码，含页面 list 权限）
--     * 财务交接批次：7300-7307（finance-batch:list 为页面权限；query/add/edit/validate/send/result/cancel）
--     * 财务交接明细：7310-7314（finance-batch-line:list 为页面权限；query/add/remove/result）
--     * 财务对账：7320-7324（reconciliation:list 为页面权限；query/add/confirm/close）
--     * 行政费用异常：7330-7335（exception:list 为页面权限；query/add/handle/resolve/close）
--     * 费用附件关联：7340-7343（file:list 为页面权限；query/bind/unbind）
--   菜单 ID 段：7300-7343（共 28 行 = 5 C + 23 F，区间内无重复 menu_id/perms）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7300 AND 7399;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7300 AND 7399;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7300 AS menu_id, '财务交接批次' AS menu_name, 206 AS order_num,
           'expense-finance-batch' AS path, 'gad/expense/finance/batch/index' AS component,
           'gad:expense:finance-batch:list' AS perms, 'GAD-10 批次8C 行政费用财务交接批次' AS remark
    UNION ALL SELECT 7310, '财务交接明细', 207, 'expense-finance-batch-line',
           'gad/expense/finance/batch-line/index',
           'gad:expense:finance-batch-line:list', 'GAD-10 批次8C 行政费用财务交接批次明细'
    UNION ALL SELECT 7320, '财务对账记录', 208, 'expense-reconciliation',
           'gad/expense/finance/reconciliation/index',
           'gad:expense:reconciliation:list', 'GAD-10 批次8C 行政费用财务对账记录'
    UNION ALL SELECT 7330, '行政费用异常', 209, 'expense-exception',
           'gad/expense/finance/exception/index',
           'gad:expense:exception:list', 'GAD-10 批次8C 行政费用异常记录'
    UNION ALL SELECT 7340, '费用附件关联', 210, 'expense-file',
           'gad/expense/finance/file/index',
           'gad:expense:file:list', 'GAD-10 批次8C 行政费用附件关联'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-10 行政费用管理'
FROM (
    SELECT 7301 AS menu_id, '交接批次查询' AS menu_name, 7300 AS parent_id, 1 AS order_num, 'gad:expense:finance-batch:query' AS perms
    UNION ALL SELECT 7302, '交接批次新增', 7300, 2, 'gad:expense:finance-batch:add'
    UNION ALL SELECT 7303, '交接批次修改', 7300, 3, 'gad:expense:finance-batch:edit'
    UNION ALL SELECT 7304, '交接批次校验', 7300, 4, 'gad:expense:finance-batch:validate'
    UNION ALL SELECT 7305, '交接批次发送', 7300, 5, 'gad:expense:finance-batch:send'
    UNION ALL SELECT 7306, '交接批次结果回写', 7300, 6, 'gad:expense:finance-batch:result'
    UNION ALL SELECT 7307, '交接批次取消', 7300, 7, 'gad:expense:finance-batch:cancel'
    UNION ALL SELECT 7311, '交接明细查询', 7310, 1, 'gad:expense:finance-batch-line:query'
    UNION ALL SELECT 7312, '交接明细新增', 7310, 2, 'gad:expense:finance-batch-line:add'
    UNION ALL SELECT 7313, '交接明细移除', 7310, 3, 'gad:expense:finance-batch-line:remove'
    UNION ALL SELECT 7314, '交接明细结果回写', 7310, 4, 'gad:expense:finance-batch-line:result'
    UNION ALL SELECT 7321, '财务对账查询', 7320, 1, 'gad:expense:reconciliation:query'
    UNION ALL SELECT 7322, '财务对账新增', 7320, 2, 'gad:expense:reconciliation:add'
    UNION ALL SELECT 7323, '财务对账确认', 7320, 3, 'gad:expense:reconciliation:confirm'
    UNION ALL SELECT 7324, '财务对账关闭', 7320, 4, 'gad:expense:reconciliation:close'
    UNION ALL SELECT 7331, '行政费用异常查询', 7330, 1, 'gad:expense:exception:query'
    UNION ALL SELECT 7332, '行政费用异常新增', 7330, 2, 'gad:expense:exception:add'
    UNION ALL SELECT 7333, '行政费用异常开始处理', 7330, 3, 'gad:expense:exception:handle'
    UNION ALL SELECT 7334, '行政费用异常解决', 7330, 4, 'gad:expense:exception:resolve'
    UNION ALL SELECT 7335, '行政费用异常关闭', 7330, 5, 'gad:expense:exception:close'
    UNION ALL SELECT 7341, '费用附件关联查询', 7340, 1, 'gad:expense:file:query'
    UNION ALL SELECT 7342, '费用附件关联绑定', 7340, 2, 'gad:expense:file:bind'
    UNION ALL SELECT 7343, '费用附件关联解绑', 7340, 3, 'gad:expense:file:unbind'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7300 AND 7399
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7300 AND 7399) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7300 AND 7399) AS grants_added;
