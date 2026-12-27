-- ============================================================
-- GAD-07 员工餐厅 批次7B：餐饮补贴、就餐记录、冲销、导入批次 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（7）：餐饮补贴标准 / 员工餐饮补贴资格 / 员工就餐记录 / 就餐记录菜品明细 /
--             就餐消费冲销 / 就餐导入批次 / 就餐导入明细
--   按钮（28）：与 CanteenSubsidyRulePermissions / CanteenEmployeeSubsidyPermissions /
--              CanteenMealRecordPermissions / CanteenMealRecordLinePermissions /
--              CanteenMealReversalPermissions / CanteenMealImportBatchPermissions /
--              CanteenMealImportLinePermissions 常量一一对应（合计 35 个权限码，含页面 list 权限）
--     * 餐饮补贴标准：6900-6904（subsidy-rule:list 为页面权限；query/add/edit/status）
--     * 员工餐饮补贴资格：6905-6910（employee-subsidy:list 为页面权限；query/add/edit/confirm/status）
--     * 员工就餐记录：6911-6915（meal-record:list 为页面权限；query/add/edit/void）
--     * 就餐记录菜品明细：6916-6920（meal-record-line:list 为页面权限；query/add/edit/replace）
--     * 就餐消费冲销：6921-6923（meal-reversal:list 为页面权限；query/add）
--     * 就餐导入批次：6924-6930（meal-import-batch:list 为页面权限；query/add/precheck/confirm/process/cancel）
--     * 就餐导入明细：6931-6934（meal-import-line:list 为页面权限；query/add/edit）
--   菜单 ID 段：6900-6934
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6900 AND 6999;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6900 AND 6999;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6900 AS menu_id, '餐饮补贴标准' AS menu_name, 178 AS order_num,
           'canteen-subsidy-rule' AS path, 'gad/canteen/meal/subsidy-rule/index' AS component,
           'gad:canteen:subsidy-rule:list' AS perms, 'GAD-07.2 员工餐饮补贴与就餐管理' AS remark
    UNION ALL SELECT 6905, '员工餐饮补贴资格', 179, 'canteen-employee-subsidy',
           'gad/canteen/meal/employee-subsidy/index',
           'gad:canteen:employee-subsidy:list', 'GAD-07.2 员工餐饮补贴与就餐管理'
    UNION ALL SELECT 6911, '员工就餐记录', 180, 'canteen-meal-record',
           'gad/canteen/meal/meal-record/index',
           'gad:canteen:meal-record:list', 'GAD-07.2 员工餐饮补贴与就餐管理'
    UNION ALL SELECT 6916, '就餐记录菜品明细', 181, 'canteen-meal-record-line',
           'gad/canteen/meal/meal-record-line/index',
           'gad:canteen:meal-record-line:list', 'GAD-07.2 员工餐饮补贴与就餐管理'
    UNION ALL SELECT 6921, '就餐消费冲销', 182, 'canteen-meal-reversal',
           'gad/canteen/meal/meal-reversal/index',
           'gad:canteen:meal-reversal:list', 'GAD-07.2 员工餐饮补贴与就餐管理'
    UNION ALL SELECT 6924, '就餐导入批次', 183, 'canteen-meal-import-batch',
           'gad/canteen/meal/meal-import-batch/index',
           'gad:canteen:meal-import-batch:list', 'GAD-07.2 员工餐饮补贴与就餐管理'
    UNION ALL SELECT 6931, '就餐导入明细', 184, 'canteen-meal-import-line',
           'gad/canteen/meal/meal-import-line/index',
           'gad:canteen:meal-import-line:list', 'GAD-07.2 员工餐饮补贴与就餐管理'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-07 员工餐厅管理'
FROM (
    SELECT 6901 AS menu_id, '餐饮补贴标准查询' AS menu_name, 6900 AS parent_id, 1 AS order_num, 'gad:canteen:subsidy-rule:query' AS perms
    UNION ALL SELECT 6902, '餐饮补贴标准新增', 6900, 2, 'gad:canteen:subsidy-rule:add'
    UNION ALL SELECT 6903, '餐饮补贴标准修改', 6900, 3, 'gad:canteen:subsidy-rule:edit'
    UNION ALL SELECT 6904, '餐饮补贴标准状态变更', 6900, 4, 'gad:canteen:subsidy-rule:status'
    UNION ALL SELECT 6906, '员工餐饮补贴资格查询', 6905, 1, 'gad:canteen:employee-subsidy:query'
    UNION ALL SELECT 6907, '员工餐饮补贴资格新增', 6905, 2, 'gad:canteen:employee-subsidy:add'
    UNION ALL SELECT 6908, '员工餐饮补贴资格修改', 6905, 3, 'gad:canteen:employee-subsidy:edit'
    UNION ALL SELECT 6909, '员工餐饮补贴资格确认', 6905, 4, 'gad:canteen:employee-subsidy:confirm'
    UNION ALL SELECT 6910, '员工餐饮补贴资格状态变更', 6905, 5, 'gad:canteen:employee-subsidy:status'
    UNION ALL SELECT 6912, '员工就餐记录查询', 6911, 1, 'gad:canteen:meal-record:query'
    UNION ALL SELECT 6913, '员工就餐记录新增', 6911, 2, 'gad:canteen:meal-record:add'
    UNION ALL SELECT 6914, '员工就餐记录修改', 6911, 3, 'gad:canteen:meal-record:edit'
    UNION ALL SELECT 6915, '员工就餐记录作废', 6911, 4, 'gad:canteen:meal-record:void'
    UNION ALL SELECT 6917, '就餐记录菜品明细查询', 6916, 1, 'gad:canteen:meal-record-line:query'
    UNION ALL SELECT 6918, '就餐记录菜品明细新增', 6916, 2, 'gad:canteen:meal-record-line:add'
    UNION ALL SELECT 6919, '就餐记录菜品明细修改', 6916, 3, 'gad:canteen:meal-record-line:edit'
    UNION ALL SELECT 6920, '就餐记录菜品明细整体替换', 6916, 4, 'gad:canteen:meal-record-line:replace'
    UNION ALL SELECT 6922, '就餐消费冲销查询', 6921, 1, 'gad:canteen:meal-reversal:query'
    UNION ALL SELECT 6923, '就餐消费冲销新增', 6921, 2, 'gad:canteen:meal-reversal:add'
    UNION ALL SELECT 6925, '就餐导入批次查询', 6924, 1, 'gad:canteen:meal-import-batch:query'
    UNION ALL SELECT 6926, '就餐导入批次新增', 6924, 2, 'gad:canteen:meal-import-batch:add'
    UNION ALL SELECT 6927, '就餐导入批次预检', 6924, 3, 'gad:canteen:meal-import-batch:precheck'
    UNION ALL SELECT 6928, '就餐导入批次确认', 6924, 4, 'gad:canteen:meal-import-batch:confirm'
    UNION ALL SELECT 6929, '就餐导入批次执行', 6924, 5, 'gad:canteen:meal-import-batch:process'
    UNION ALL SELECT 6930, '就餐导入批次取消', 6924, 6, 'gad:canteen:meal-import-batch:cancel'
    UNION ALL SELECT 6932, '就餐导入明细查询', 6931, 1, 'gad:canteen:meal-import-line:query'
    UNION ALL SELECT 6933, '就餐导入明细新增', 6931, 2, 'gad:canteen:meal-import-line:add'
    UNION ALL SELECT 6934, '就餐导入明细修改', 6931, 3, 'gad:canteen:meal-import-line:edit'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6900 AND 6999
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6900 AND 6999) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6900 AND 6999) AS grants_added;
