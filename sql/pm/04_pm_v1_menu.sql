-- ============================================================================
-- 制造业 ERP 项目管理 V1.0 —— 菜单与权限（幂等：按 parent_id+path / parent_id+perms 守卫）
-- 根目录：项目管理 (path='pm', parent_id=0)；12 个业务页 + 62 个按钮权限
-- component 不带前导斜杠，对应 bory-ui/src/views/pm/<page>/index.vue
-- ============================================================================

SET @pm_dir_id = (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'pm' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目管理', 0, 16, 'pm', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'component', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'pm');

SET @pm_dir_id = (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'pm' LIMIT 1);

-- 项目工作台
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目工作台', @pm_dir_id, 10, 'workbench', 'pm/workbench/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:workbench:view', 'dashboard', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'workbench');
SET @page_workbench := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'workbench' LIMIT 1);

-- 项目档案
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目档案', @pm_dir_id, 20, 'project', 'pm/project/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:project:list', 'list', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'project');
SET @page_project := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'project' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目查询', @page_project, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_project IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_project AND perms = 'pm:project:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目新增', @page_project, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_project IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_project AND perms = 'pm:project:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目修改', @page_project, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_project IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_project AND perms = 'pm:project:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目删除', @page_project, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_project IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_project AND perms = 'pm:project:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目导出', @page_project, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:export', '#', 'admin', NOW()
FROM DUAL WHERE @page_project IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_project AND perms = 'pm:project:export');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目状态变更', @page_project, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:project:status', '#', 'admin', NOW()
FROM DUAL WHERE @page_project IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_project AND perms = 'pm:project:status');

-- 任务中心
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务中心', @pm_dir_id, 30, 'task', 'pm/task/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:task:list', 'guide', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'task');
SET @page_task := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'task' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务查询', @page_task, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务新增', @page_task, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务修改', @page_task, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务删除', @page_task, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务导出', @page_task, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:export', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:export');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务负责人维护', @page_task, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:member', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:member');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务进度更新', @page_task, 7, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:progress', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:progress');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '工时登记', @page_task, 8, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:worklog', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:worklog');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '任务依赖维护', @page_task, 9, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:task:dependency', '#', 'admin', NOW()
FROM DUAL WHERE @page_task IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_task AND perms = 'pm:task:dependency');

-- 预算中心
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算中心', @pm_dir_id, 40, 'budget', 'pm/budget/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:budget:list', 'money', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'budget');
SET @page_budget := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'budget' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算查询', @page_budget, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:budget:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_budget IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_budget AND perms = 'pm:budget:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算新增', @page_budget, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:budget:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_budget IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_budget AND perms = 'pm:budget:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算修改', @page_budget, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:budget:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_budget IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_budget AND perms = 'pm:budget:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算删除', @page_budget, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:budget:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_budget IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_budget AND perms = 'pm:budget:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算分配', @page_budget, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:budget:allocation', '#', 'admin', NOW()
FROM DUAL WHERE @page_budget IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_budget AND perms = 'pm:budget:allocation');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预算调整', @page_budget, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:budget:change', '#', 'admin', NOW()
FROM DUAL WHERE @page_budget IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_budget AND perms = 'pm:budget:change');

-- 成本管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本管理', @pm_dir_id, 50, 'cost', 'pm/cost/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:cost:list', 'chart', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'cost');
SET @page_cost := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'cost' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本查询', @page_cost, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:cost:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_cost IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_cost AND perms = 'pm:cost:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本新增', @page_cost, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:cost:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_cost IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_cost AND perms = 'pm:cost:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本修改', @page_cost, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:cost:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_cost IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_cost AND perms = 'pm:cost:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本删除', @page_cost, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:cost:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_cost IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_cost AND perms = 'pm:cost:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本确认', @page_cost, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:cost:confirm', '#', 'admin', NOW()
FROM DUAL WHERE @page_cost IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_cost AND perms = 'pm:cost:confirm');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '成本作废', @page_cost, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:cost:void', '#', 'admin', NOW()
FROM DUAL WHERE @page_cost IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_cost AND perms = 'pm:cost:void');

-- 需求管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求管理', @pm_dir_id, 60, 'requirement', 'pm/requirement/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:requirement:list', 'documentation', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'requirement');
SET @page_requirement := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'requirement' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求查询', @page_requirement, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:requirement:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_requirement IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_requirement AND perms = 'pm:requirement:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求新增', @page_requirement, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:requirement:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_requirement IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_requirement AND perms = 'pm:requirement:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求修改', @page_requirement, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:requirement:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_requirement IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_requirement AND perms = 'pm:requirement:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求删除', @page_requirement, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:requirement:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_requirement IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_requirement AND perms = 'pm:requirement:remove');

-- 研发管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '研发管理', @pm_dir_id, 70, 'rd', 'pm/rd/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:rd:list', 'build', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'rd');
SET @page_rd := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'rd' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '研发查询', @page_rd, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:rd:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_rd IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_rd AND perms = 'pm:rd:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '研发新增', @page_rd, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:rd:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_rd IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_rd AND perms = 'pm:rd:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '研发修改', @page_rd, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:rd:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_rd IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_rd AND perms = 'pm:rd:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '研发删除', @page_rd, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:rd:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_rd IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_rd AND perms = 'pm:rd:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT 'BOM维护', @page_rd, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:rd:bom', '#', 'admin', NOW()
FROM DUAL WHERE @page_rd IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_rd AND perms = 'pm:rd:bom');

-- 试制品质
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '试制品质', @pm_dir_id, 80, 'prototype', 'pm/prototype/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:prototype:list', 'checkbox', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'prototype');
SET @page_prototype := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'prototype' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '试制查询', @page_prototype, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:prototype:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_prototype IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_prototype AND perms = 'pm:prototype:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '试制新增', @page_prototype, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:prototype:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_prototype IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_prototype AND perms = 'pm:prototype:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '试制修改', @page_prototype, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:prototype:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_prototype IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_prototype AND perms = 'pm:prototype:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '试制删除', @page_prototype, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:prototype:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_prototype IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_prototype AND perms = 'pm:prototype:remove');

-- 问题变更
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '问题变更', @pm_dir_id, 90, 'issue', 'pm/issue/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:issue:list', 'bug', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'issue');
SET @page_issue := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'issue' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '问题查询', @page_issue, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:issue:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_issue IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_issue AND perms = 'pm:issue:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '问题新增', @page_issue, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:issue:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_issue IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_issue AND perms = 'pm:issue:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '问题修改', @page_issue, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:issue:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_issue IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_issue AND perms = 'pm:issue:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '问题删除', @page_issue, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:issue:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_issue IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_issue AND perms = 'pm:issue:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '问题关闭', @page_issue, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:issue:close', '#', 'admin', NOW()
FROM DUAL WHERE @page_issue IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_issue AND perms = 'pm:issue:close');

-- 交付物
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付物', @pm_dir_id, 100, 'deliverable', 'pm/deliverable/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:deliverable:list', 'clipboard', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'deliverable');
SET @page_deliverable := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'deliverable' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付物查询', @page_deliverable, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_deliverable IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_deliverable AND perms = 'pm:deliverable:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付物新增', @page_deliverable, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_deliverable IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_deliverable AND perms = 'pm:deliverable:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付物修改', @page_deliverable, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_deliverable IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_deliverable AND perms = 'pm:deliverable:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付物删除', @page_deliverable, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_deliverable IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_deliverable AND perms = 'pm:deliverable:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付物审核', @page_deliverable, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:review', '#', 'admin', NOW()
FROM DUAL WHERE @page_deliverable IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_deliverable AND perms = 'pm:deliverable:review');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '交付登记', @page_deliverable, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:deliverable:deliver', '#', 'admin', NOW()
FROM DUAL WHERE @page_deliverable IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_deliverable AND perms = 'pm:deliverable:deliver');

-- 文件中心
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '文件中心', @pm_dir_id, 110, 'file', 'pm/file/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:file:list', 'upload', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'file');
SET @page_file := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'file' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '文件查询', @page_file, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_file IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_file AND perms = 'pm:file:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '文件上传', @page_file, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:upload', '#', 'admin', NOW()
FROM DUAL WHERE @page_file IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_file AND perms = 'pm:file:upload');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '文件下载', @page_file, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:download', '#', 'admin', NOW()
FROM DUAL WHERE @page_file IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_file AND perms = 'pm:file:download');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '文件删除', @page_file, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_file IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_file AND perms = 'pm:file:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '目录维护', @page_file, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:folder', '#', 'admin', NOW()
FROM DUAL WHERE @page_file IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_file AND perms = 'pm:file:folder');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '文件授权', @page_file, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:file:permission', '#', 'admin', NOW()
FROM DUAL WHERE @page_file IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_file AND perms = 'pm:file:permission');

-- 结项管理
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '结项管理', @pm_dir_id, 120, 'closure', 'pm/closure/index', NULL, '', 1, 0, 'C', '0', '0', 'pm:closure:list', 'star', 'admin', NOW()
FROM DUAL WHERE @pm_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'closure');
SET @page_closure := (SELECT menu_id FROM sys_menu WHERE parent_id = @pm_dir_id AND path = 'closure' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '结项查询', @page_closure, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:closure:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_closure IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_closure AND perms = 'pm:closure:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '结项检查', @page_closure, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:closure:check', '#', 'admin', NOW()
FROM DUAL WHERE @page_closure IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_closure AND perms = 'pm:closure:check');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '执行结项', @page_closure, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:closure:close', '#', 'admin', NOW()
FROM DUAL WHERE @page_closure IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_closure AND perms = 'pm:closure:close');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '项目重开', @page_closure, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pm:closure:reopen', '#', 'admin', NOW()
FROM DUAL WHERE @page_closure IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_closure AND perms = 'pm:closure:reopen');
