-- ============================================================
-- GAD-07 员工餐厅 批次7A：餐厅基础档案、资格、供餐计划与业务历史 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（11）：员工餐厅档案 / 餐厅区域 / 餐厅餐次定义 / 菜品分类 / 菜品档案 / 餐厅菜单 /
--              菜单明细 / 供餐计划 / 员工就餐资格规则 / 员工就餐资格 / 餐厅业务历史
--   按钮（47）：与 CanteenPermissions / CanteenAreaPermissions / CanteenMealPeriodPermissions /
--               CanteenDishCategoryPermissions / CanteenDishPermissions / CanteenMenuPermissions /
--               CanteenMenuLinePermissions / CanteenServicePlanPermissions /
--               CanteenEligibilityRulePermissions / CanteenEmployeeEligibilityPermissions /
--               CanteenBusinessHistoryPermissions 常量一一对应（合计 58 个权限码，含页面 list 权限）
--     * 员工餐厅档案：6800-6804（canteen:list 为页面权限；query/add/edit/status）
--     * 餐厅区域：6805-6809（area:list 为页面权限；query/add/edit/status）
--     * 餐厅餐次定义：6810-6814（meal-period:list 为页面权限；query/add/edit/status）
--     * 菜品分类：6815-6819（dish-category:list 为页面权限；query/add/edit/status）
--     * 菜品档案：6820-6824（dish:list 为页面权限；query/add/edit/status）
--     * 餐厅菜单：6825-6831（menu:list 为页面权限；query/add/edit/publish/expire/cancel）
--     * 菜单明细：6832-6836（menu-line:list 为页面权限；query/add/edit/status）
--     * 供餐计划：6837-6844（service-plan:list 为页面权限；query/add/edit/ready/serve/complete/cancel）
--     * 员工就餐资格规则：6845-6849（eligibility-rule:list 为页面权限；query/add/edit/status）
--     * 员工就餐资格：6850-6855（employee-eligibility:list 为页面权限；query/add/edit/confirm/status）
--     * 餐厅业务历史：6856-6857（business-history:list 为页面权限；query）
--   菜单 ID 段：6800-6857
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 6800 AND 6857;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 6800 AND 6857;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 6800 AS menu_id, '员工餐厅档案' AS menu_name, 165 AS order_num,
           'canteen' AS path, 'gad/canteen/base/canteen/index' AS component,
           'gad:canteen:canteen:list' AS perms, 'GAD-07.1 员工餐厅基础档案与公共历史' AS remark
    UNION ALL SELECT 6805, '餐厅区域', 166, 'canteen-area', 'gad/canteen/base/area/index',
           'gad:canteen:area:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6810, '餐厅餐次定义', 167, 'canteen-meal-period', 'gad/canteen/base/meal-period/index',
           'gad:canteen:meal-period:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6815, '菜品分类', 168, 'canteen-dish-category', 'gad/canteen/base/dish-category/index',
           'gad:canteen:dish-category:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6820, '菜品档案', 169, 'canteen-dish', 'gad/canteen/base/dish/index',
           'gad:canteen:dish:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6825, '餐厅菜单', 170, 'canteen-menu', 'gad/canteen/base/menu/index',
           'gad:canteen:menu:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6832, '菜单明细', 171, 'canteen-menu-line', 'gad/canteen/base/menu-line/index',
           'gad:canteen:menu-line:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6837, '供餐计划', 172, 'canteen-service-plan', 'gad/canteen/base/service-plan/index',
           'gad:canteen:service-plan:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6845, '员工就餐资格规则', 173, 'canteen-eligibility-rule', 'gad/canteen/base/eligibility-rule/index',
           'gad:canteen:eligibility-rule:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6850, '员工就餐资格', 174, 'canteen-employee-eligibility', 'gad/canteen/base/employee-eligibility/index',
           'gad:canteen:employee-eligibility:list', 'GAD-07.1 员工餐厅基础档案与公共历史'
    UNION ALL SELECT 6856, '餐厅业务历史', 175, 'canteen-business-history', 'gad/canteen/base/business-history/index',
           'gad:canteen:business-history:list', 'GAD-07.1 餐厅业务状态及操作历史'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-07 员工餐厅管理'
FROM (
    SELECT 6801 AS menu_id, '员工餐厅档案查询' AS menu_name, 6800 AS parent_id, 1 AS order_num, 'gad:canteen:canteen:query' AS perms
    UNION ALL SELECT 6802, '员工餐厅档案新增', 6800, 2, 'gad:canteen:canteen:add'
    UNION ALL SELECT 6803, '员工餐厅档案修改', 6800, 3, 'gad:canteen:canteen:edit'
    UNION ALL SELECT 6804, '员工餐厅档案状态变更', 6800, 4, 'gad:canteen:canteen:status'
    UNION ALL SELECT 6806, '餐厅区域查询', 6805, 1, 'gad:canteen:area:query'
    UNION ALL SELECT 6807, '餐厅区域新增', 6805, 2, 'gad:canteen:area:add'
    UNION ALL SELECT 6808, '餐厅区域修改', 6805, 3, 'gad:canteen:area:edit'
    UNION ALL SELECT 6809, '餐厅区域状态变更', 6805, 4, 'gad:canteen:area:status'
    UNION ALL SELECT 6811, '餐厅餐次查询', 6810, 1, 'gad:canteen:meal-period:query'
    UNION ALL SELECT 6812, '餐厅餐次新增', 6810, 2, 'gad:canteen:meal-period:add'
    UNION ALL SELECT 6813, '餐厅餐次修改', 6810, 3, 'gad:canteen:meal-period:edit'
    UNION ALL SELECT 6814, '餐厅餐次状态变更', 6810, 4, 'gad:canteen:meal-period:status'
    UNION ALL SELECT 6816, '菜品分类查询', 6815, 1, 'gad:canteen:dish-category:query'
    UNION ALL SELECT 6817, '菜品分类新增', 6815, 2, 'gad:canteen:dish-category:add'
    UNION ALL SELECT 6818, '菜品分类修改', 6815, 3, 'gad:canteen:dish-category:edit'
    UNION ALL SELECT 6819, '菜品分类状态变更', 6815, 4, 'gad:canteen:dish-category:status'
    UNION ALL SELECT 6821, '菜品档案查询', 6820, 1, 'gad:canteen:dish:query'
    UNION ALL SELECT 6822, '菜品档案新增', 6820, 2, 'gad:canteen:dish:add'
    UNION ALL SELECT 6823, '菜品档案修改', 6820, 3, 'gad:canteen:dish:edit'
    UNION ALL SELECT 6824, '菜品档案状态变更', 6820, 4, 'gad:canteen:dish:status'
    UNION ALL SELECT 6826, '餐厅菜单查询', 6825, 1, 'gad:canteen:menu:query'
    UNION ALL SELECT 6827, '餐厅菜单新增', 6825, 2, 'gad:canteen:menu:add'
    UNION ALL SELECT 6828, '餐厅菜单修改', 6825, 3, 'gad:canteen:menu:edit'
    UNION ALL SELECT 6829, '餐厅菜单发布', 6825, 4, 'gad:canteen:menu:publish'
    UNION ALL SELECT 6830, '餐厅菜单失效', 6825, 5, 'gad:canteen:menu:expire'
    UNION ALL SELECT 6831, '餐厅菜单取消', 6825, 6, 'gad:canteen:menu:cancel'
    UNION ALL SELECT 6833, '菜单明细查询', 6832, 1, 'gad:canteen:menu-line:query'
    UNION ALL SELECT 6834, '菜单明细新增', 6832, 2, 'gad:canteen:menu-line:add'
    UNION ALL SELECT 6835, '菜单明细修改', 6832, 3, 'gad:canteen:menu-line:edit'
    UNION ALL SELECT 6836, '菜单明细状态变更', 6832, 4, 'gad:canteen:menu-line:status'
    UNION ALL SELECT 6838, '供餐计划查询', 6837, 1, 'gad:canteen:service-plan:query'
    UNION ALL SELECT 6839, '供餐计划新增', 6837, 2, 'gad:canteen:service-plan:add'
    UNION ALL SELECT 6840, '供餐计划修改', 6837, 3, 'gad:canteen:service-plan:edit'
    UNION ALL SELECT 6841, '供餐计划确认', 6837, 4, 'gad:canteen:service-plan:ready'
    UNION ALL SELECT 6842, '供餐计划开始供餐', 6837, 5, 'gad:canteen:service-plan:serve'
    UNION ALL SELECT 6843, '供餐计划完成供餐', 6837, 6, 'gad:canteen:service-plan:complete'
    UNION ALL SELECT 6844, '供餐计划取消', 6837, 7, 'gad:canteen:service-plan:cancel'
    UNION ALL SELECT 6846, '就餐资格规则查询', 6845, 1, 'gad:canteen:eligibility-rule:query'
    UNION ALL SELECT 6847, '就餐资格规则新增', 6845, 2, 'gad:canteen:eligibility-rule:add'
    UNION ALL SELECT 6848, '就餐资格规则修改', 6845, 3, 'gad:canteen:eligibility-rule:edit'
    UNION ALL SELECT 6849, '就餐资格规则状态变更', 6845, 4, 'gad:canteen:eligibility-rule:status'
    UNION ALL SELECT 6851, '员工就餐资格查询', 6850, 1, 'gad:canteen:employee-eligibility:query'
    UNION ALL SELECT 6852, '员工就餐资格新增', 6850, 2, 'gad:canteen:employee-eligibility:add'
    UNION ALL SELECT 6853, '员工就餐资格修改', 6850, 3, 'gad:canteen:employee-eligibility:edit'
    UNION ALL SELECT 6854, '员工就餐资格确认', 6850, 4, 'gad:canteen:employee-eligibility:confirm'
    UNION ALL SELECT 6855, '员工就餐资格状态变更', 6850, 5, 'gad:canteen:employee-eligibility:status'
    UNION ALL SELECT 6857, '餐厅业务历史查询', 6856, 1, 'gad:canteen:business-history:query'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 6800 AND 6857
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 6800 AND 6857) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 6800 AND 6857) AS grants_added;
