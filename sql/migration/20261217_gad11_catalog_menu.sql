-- ============================================================
-- GAD-11 行政报表中心 批次9A：报表分类、报表定义、版本历史、数据集、数据集字段、指标 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（6）：报表分类 / 报表定义 / 报表版本历史 / 报表数据集 / 数据集字段 / 报表指标
--   按钮（23）：与 ReportCategoryPermissions / ReportDefinitionPermissions /
--               ReportDefinitionVersionPermissions / ReportDatasetPermissions /
--               ReportDatasetFieldPermissions / ReportMetricPermissions 常量一一对应
--               （合计 29 个权限码，含页面 list 权限）
--     * 报表分类：7400-7404（category:list 为页面权限；query/add/edit/status）
--     * 报表定义：7410-7416（definition:list 为页面权限；query/add/edit/publish/status/new-version）
--     * 报表版本历史：7420-7421（definition-version:list 为页面权限；query）
--     * 报表数据集：7430-7434（dataset:list 为页面权限；query/add/edit/status）
--     * 数据集字段：7440-7444（dataset-field:list 为页面权限；query/add/edit/status）
--     * 报表指标：7450-7454（metric:list 为页面权限；query/add/edit/status）
--   菜单 ID 段：7400-7499（本批实际使用 7400-7454）
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7400 AND 7499;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7400 AND 7499;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 7400 AS menu_id, '报表分类' AS menu_name, 212 AS order_num,
           'report-category' AS path, 'gad/report/catalog/category/index' AS component,
           'gad:report:category:list' AS perms, 'GAD-11 批次9A 行政报表分类' AS remark
    UNION ALL SELECT 7410, '报表定义', 213, 'report-definition', 'gad/report/catalog/definition/index',
           'gad:report:definition:list', 'GAD-11 批次9A 行政报表定义'
    UNION ALL SELECT 7420, '报表版本历史', 214, 'report-definition-version',
           'gad/report/catalog/definition-version/index',
           'gad:report:definition-version:list', 'GAD-11 批次9A 行政报表版本历史'
    UNION ALL SELECT 7430, '报表数据集', 215, 'report-dataset', 'gad/report/catalog/dataset/index',
           'gad:report:dataset:list', 'GAD-11 批次9A 行政报表数据集'
    UNION ALL SELECT 7440, '数据集字段', 216, 'report-dataset-field',
           'gad/report/catalog/dataset-field/index',
           'gad:report:dataset-field:list', 'GAD-11 批次9A 行政报表数据集字段'
    UNION ALL SELECT 7450, '报表指标', 217, 'report-metric', 'gad/report/catalog/metric/index',
           'gad:report:metric:list', 'GAD-11 批次9A 行政报表指标定义'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-11 行政报表中心'
FROM (
    SELECT 7401 AS menu_id, '报表分类查询' AS menu_name, 7400 AS parent_id, 1 AS order_num, 'gad:report:category:query' AS perms
    UNION ALL SELECT 7402, '报表分类新增', 7400, 2, 'gad:report:category:add'
    UNION ALL SELECT 7403, '报表分类修改', 7400, 3, 'gad:report:category:edit'
    UNION ALL SELECT 7404, '报表分类状态变更', 7400, 4, 'gad:report:category:status'
    UNION ALL SELECT 7411, '报表定义查询', 7410, 1, 'gad:report:definition:query'
    UNION ALL SELECT 7412, '报表定义新增', 7410, 2, 'gad:report:definition:add'
    UNION ALL SELECT 7413, '报表定义修改', 7410, 3, 'gad:report:definition:edit'
    UNION ALL SELECT 7414, '报表定义发布', 7410, 4, 'gad:report:definition:publish'
    UNION ALL SELECT 7415, '报表定义状态变更', 7410, 5, 'gad:report:definition:status'
    UNION ALL SELECT 7416, '报表定义版本升级', 7410, 6, 'gad:report:definition:new-version'
    UNION ALL SELECT 7421, '报表版本历史查询', 7420, 1, 'gad:report:definition-version:query'
    UNION ALL SELECT 7431, '报表数据集查询', 7430, 1, 'gad:report:dataset:query'
    UNION ALL SELECT 7432, '报表数据集新增', 7430, 2, 'gad:report:dataset:add'
    UNION ALL SELECT 7433, '报表数据集修改', 7430, 3, 'gad:report:dataset:edit'
    UNION ALL SELECT 7434, '报表数据集状态变更', 7430, 4, 'gad:report:dataset:status'
    UNION ALL SELECT 7441, '数据集字段查询', 7440, 1, 'gad:report:dataset-field:query'
    UNION ALL SELECT 7442, '数据集字段新增', 7440, 2, 'gad:report:dataset-field:add'
    UNION ALL SELECT 7443, '数据集字段修改', 7440, 3, 'gad:report:dataset-field:edit'
    UNION ALL SELECT 7444, '数据集字段状态变更', 7440, 4, 'gad:report:dataset-field:status'
    UNION ALL SELECT 7451, '报表指标查询', 7450, 1, 'gad:report:metric:query'
    UNION ALL SELECT 7452, '报表指标新增', 7450, 2, 'gad:report:metric:add'
    UNION ALL SELECT 7453, '报表指标修改', 7450, 3, 'gad:report:metric:edit'
    UNION ALL SELECT 7454, '报表指标状态变更', 7450, 4, 'gad:report:metric:status'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 7400 AND 7499
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 7400 AND 7499) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 7400 AND 7499) AS grants_added;
