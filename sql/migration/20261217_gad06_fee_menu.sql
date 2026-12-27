-- ============================================================
-- GAD-06 宿舍管理 批次6D：宿舍收费标准 / 宿舍费用账单 / 宿舍费用账单明细 /
--                         宿舍费用归集交接 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（4）：宿舍收费标准 / 宿舍费用账单 / 宿舍费用账单明细 / 宿舍费用归集交接
--   按钮（23）：与 DormFeeRulePermissions / DormBillPermissions /
--               DormBillLinePermissions / DormExpenseSyncPermissions 常量一一对应
--               （合计 27 个权限码，含页面 list 权限）
--     * 宿舍收费标准：6600-6604（fee-rule:list 为页面权限；query/add/edit/status）
--     * 宿舍费用账单：6610-6617（bill:list 为页面权限；query/add/edit/confirm/issue/payment/void）
--     * 宿舍费用账单明细：6620-6625（bill-line:list 为页面权限；query/add/edit/delete/replace）
--     * 宿舍费用归集交接：6630-6637（expense-sync:list 为页面权限；query/check/trigger/retry/success/fail/reverse）
--   菜单 ID 段：6600-6637（区块 6600-6699）
--   页面 order_num：150-153（顺序承接批次6C）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6600 AND 6699;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6600 AND 6699;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6600 AS menu_id, '宿舍收费标准' AS menu_name, 150 AS order_num,
           'dorm-fee-rule' AS path, 'gad/dorm/fee/fee-rule/index' AS component,
           'gad:dorm:fee-rule:list' AS perms, 'GAD-06.23 宿舍收费标准' AS remark
    UNION ALL SELECT 6610, '宿舍费用账单', 151, 'dorm-bill',
           'gad/dorm/fee/bill/index',
           'gad:dorm:bill:list', 'GAD-06.24 宿舍费用账单'
    UNION ALL SELECT 6620, '宿舍费用账单明细', 152, 'dorm-bill-line',
           'gad/dorm/fee/bill-line/index',
           'gad:dorm:bill-line:list', 'GAD-06.25 宿舍费用账单明细'
    UNION ALL SELECT 6630, '宿舍费用归集交接', 153, 'dorm-expense-sync',
           'gad/dorm/fee/expense-sync/index',
           'gad:dorm:expense-sync:list', 'GAD-06.26 宿舍费用归集交接'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-06 宿舍管理'
FROM (
    SELECT 6601 AS menu_id, '收费标准查询' AS menu_name, 6600 AS parent_id, 1 AS order_num, 'gad:dorm:fee-rule:query' AS perms
    UNION ALL SELECT 6602, '收费标准新增', 6600, 2, 'gad:dorm:fee-rule:add'
    UNION ALL SELECT 6603, '收费标准修改', 6600, 3, 'gad:dorm:fee-rule:edit'
    UNION ALL SELECT 6604, '收费标准状态变更', 6600, 4, 'gad:dorm:fee-rule:status'
    UNION ALL SELECT 6611, '宿舍账单查询', 6610, 1, 'gad:dorm:bill:query'
    UNION ALL SELECT 6612, '宿舍账单新增', 6610, 2, 'gad:dorm:bill:add'
    UNION ALL SELECT 6613, '宿舍账单修改', 6610, 3, 'gad:dorm:bill:edit'
    UNION ALL SELECT 6614, '宿舍账单确认', 6610, 4, 'gad:dorm:bill:confirm'
    UNION ALL SELECT 6615, '宿舍账单发布', 6610, 5, 'gad:dorm:bill:issue'
    UNION ALL SELECT 6616, '宿舍账单收款', 6610, 6, 'gad:dorm:bill:payment'
    UNION ALL SELECT 6617, '宿舍账单作废', 6610, 7, 'gad:dorm:bill:void'
    UNION ALL SELECT 6621, '账单明细查询', 6620, 1, 'gad:dorm:bill-line:query'
    UNION ALL SELECT 6622, '账单明细新增', 6620, 2, 'gad:dorm:bill-line:add'
    UNION ALL SELECT 6623, '账单明细修改', 6620, 3, 'gad:dorm:bill-line:edit'
    UNION ALL SELECT 6624, '账单明细删除', 6620, 4, 'gad:dorm:bill-line:delete'
    UNION ALL SELECT 6625, '账单明细整体替换', 6620, 5, 'gad:dorm:bill-line:replace'
    UNION ALL SELECT 6631, '费用归集交接查询', 6630, 1, 'gad:dorm:expense-sync:query'
    UNION ALL SELECT 6632, '费用归集对账', 6630, 2, 'gad:dorm:expense-sync:check'
    UNION ALL SELECT 6633, '费用归集发起', 6630, 3, 'gad:dorm:expense-sync:trigger'
    UNION ALL SELECT 6634, '费用归集重试', 6630, 4, 'gad:dorm:expense-sync:retry'
    UNION ALL SELECT 6635, '费用归集成功回写', 6630, 5, 'gad:dorm:expense-sync:success'
    UNION ALL SELECT 6636, '费用归集失败回写', 6630, 6, 'gad:dorm:expense-sync:fail'
    UNION ALL SELECT 6637, '费用归集冲销', 6630, 7, 'gad:dorm:expense-sync:reverse'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6600 AND 6699
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6600 AND 6699) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6600 AND 6699) AS grants_added;
