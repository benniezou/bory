-- ============================================================================
-- 制造业 ERP 项目管理 V1.0 —— 补充菜单：项目变更页
-- 方案原有 12 个页面中未含「项目变更」独立入口；实现为聚合页，需补挂菜单。
-- 权限沿用 pm:project:query / pm:project:edit（与控制器一致，不新增权限种子）。
-- 幂等：按 parent_id+path 守卫。
-- ============================================================================

SET @pm_dir_id = (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'pm' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目变更', @pm_dir_id, 95, 'change', 'pm/change/index', NULL, 'PmChange', 1, 0, 'C', '0', '0', 'pm:project:query', 'edit', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'change');
