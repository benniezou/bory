-- ============================================================
-- GAD-03 办公资源管理 批次4A：资源分类 / 属性模板 / 属性字段 / 分类模板绑定 / 分类专属属性 / 分类业务规则 菜单与权限种子
--   父目录：4653（行政管理）
--   页面（6）：资源分类 / 属性模板 / 属性字段 / 分类模板绑定 / 分类专属属性 / 分类业务规则
--   按钮（27）：与 ResourceCategoryPermissions / ResourceAttributeTemplatePermissions /
--               ResourceAttributeFieldPermissions / ResourceCategoryTemplatePermissions /
--               ResourceCategoryAttributePermissions / ResourceCategoryRulePermissions 常量一一对应
--               （合计 33 个权限码，含页面 list 权限）
--     * 资源分类：5600-5606（category:list 为页面权限；query/add/edit/status/version/lifecycle）
--     * 属性模板：5610-5614（template:list 为页面权限；query/add/edit/status）
--     * 属性字段：5615-5619（field:list 为页面权限；query/add/edit/status）
--     * 分类模板绑定：5620-5624（category-template:list 为页面权限；query/add/edit/status）
--     * 分类专属属性：5625-5629（category-attribute:list 为页面权限；query/add/edit/status）
--     * 分类业务规则：5630-5635（rule:list 为页面权限；query/add/edit/status/history）
--   菜单 ID 段：5600-5635
--
-- 幂等：按 menu_id 与 perms 双键 NOT EXISTS 守卫，可重复执行。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 5600 AND 5635;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 5600 AND 5635;
-- ============================================================

SET NAMES utf8mb4;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, 4653, x.order_num, x.path, x.component, '', '',
       1, 0, 'C', '0', '0', x.perms, '#', 'admin', NOW(), x.remark
FROM (
    SELECT 5600 AS menu_id, '资源分类' AS menu_name, 70 AS order_num,
           'resource-category' AS path, 'gad/resource/category/index' AS component,
           'gad:resource:category:list' AS perms, 'GAD-03.1 办公资源分类配置' AS remark
    UNION ALL SELECT 5610, '属性模板', 71, 'attribute-template', 'gad/resource/attribute-template/index',
           'gad:resource:template:list', 'GAD-03.2 办公资源属性模板'
    UNION ALL SELECT 5615, '属性字段', 72, 'attribute-field', 'gad/resource/attribute-field/index',
           'gad:resource:field:list', 'GAD-03.3 属性模板字段定义'
    UNION ALL SELECT 5620, '分类模板绑定', 73, 'category-template', 'gad/resource/category-template/index',
           'gad:resource:category-template:list', 'GAD-03.4 分类与属性模板绑定'
    UNION ALL SELECT 5625, '分类专属属性', 74, 'category-attribute', 'gad/resource/category-attribute/index',
           'gad:resource:category-attribute:list', 'GAD-03.5 分类专属属性配置'
    UNION ALL SELECT 5630, '分类业务规则', 75, 'category-rule', 'gad/resource/category-rule/index',
           'gad:resource:rule:list', 'GAD-03.6 分类业务规则配置'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_by, create_time, remark)
SELECT x.menu_id, x.menu_name, x.parent_id, x.order_num, '', NULL, NULL, '',
       1, 0, 'F', '0', '0', x.perms, '#', 'admin', NOW(), 'GAD-03 办公资源管理'
FROM (
    SELECT 5601 AS menu_id, '资源分类查询' AS menu_name, 5600 AS parent_id, 1 AS order_num, 'gad:resource:category:query' AS perms
    UNION ALL SELECT 5602, '资源分类新增', 5600, 2, 'gad:resource:category:add'
    UNION ALL SELECT 5603, '资源分类修改', 5600, 3, 'gad:resource:category:edit'
    UNION ALL SELECT 5604, '资源分类状态变更', 5600, 4, 'gad:resource:category:status'
    UNION ALL SELECT 5605, '资源分类版本查询', 5600, 5, 'gad:resource:category:version'
    UNION ALL SELECT 5606, '资源分类生命周期与回退', 5600, 6, 'gad:resource:category:lifecycle'
    UNION ALL SELECT 5611, '属性模板查询', 5610, 1, 'gad:resource:template:query'
    UNION ALL SELECT 5612, '属性模板新增', 5610, 2, 'gad:resource:template:add'
    UNION ALL SELECT 5613, '属性模板修改', 5610, 3, 'gad:resource:template:edit'
    UNION ALL SELECT 5614, '属性模板状态变更', 5610, 4, 'gad:resource:template:status'
    UNION ALL SELECT 5616, '属性字段查询', 5615, 1, 'gad:resource:field:query'
    UNION ALL SELECT 5617, '属性字段新增', 5615, 2, 'gad:resource:field:add'
    UNION ALL SELECT 5618, '属性字段修改', 5615, 3, 'gad:resource:field:edit'
    UNION ALL SELECT 5619, '属性字段状态变更', 5615, 4, 'gad:resource:field:status'
    UNION ALL SELECT 5621, '分类模板绑定查询', 5620, 1, 'gad:resource:category-template:query'
    UNION ALL SELECT 5622, '分类模板绑定新增', 5620, 2, 'gad:resource:category-template:add'
    UNION ALL SELECT 5623, '分类模板绑定修改', 5620, 3, 'gad:resource:category-template:edit'
    UNION ALL SELECT 5624, '分类模板绑定状态变更', 5620, 4, 'gad:resource:category-template:status'
    UNION ALL SELECT 5626, '分类专属属性查询', 5625, 1, 'gad:resource:category-attribute:query'
    UNION ALL SELECT 5627, '分类专属属性新增', 5625, 2, 'gad:resource:category-attribute:add'
    UNION ALL SELECT 5628, '分类专属属性修改', 5625, 3, 'gad:resource:category-attribute:edit'
    UNION ALL SELECT 5629, '分类专属属性状态变更', 5625, 4, 'gad:resource:category-attribute:status'
    UNION ALL SELECT 5631, '分类业务规则查询', 5630, 1, 'gad:resource:rule:query'
    UNION ALL SELECT 5632, '分类业务规则新增', 5630, 2, 'gad:resource:rule:add'
    UNION ALL SELECT 5633, '分类业务规则修改', 5630, 3, 'gad:resource:rule:edit'
    UNION ALL SELECT 5634, '分类业务规则状态变更', 5630, 4, 'gad:resource:rule:status'
    UNION ALL SELECT 5635, '分类业务规则变更历史', 5630, 5, 'gad:resource:rule:history'
) x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m
                   WHERE m.menu_id = x.menu_id OR m.perms = x.perms);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 5600 AND 5635
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                   WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

SELECT (SELECT COUNT(*) FROM sys_menu WHERE menu_id BETWEEN 5600 AND 5635) AS menus_added,
       (SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 1 AND menu_id BETWEEN 5600 AND 5635) AS grants_added;
