-- ============================================================================
-- 制造业 ERP PMC 生产计划管理中心 V1.0 —— 菜单与权限（幂等：按 parent_id+path / parent_id+perms 守卫）
-- 根目录：生产计划管理 (path='pmc', parent_id=0, order_num=17)；7 个业务页 + 32 个按钮权限。
-- component 不带前导斜杠，对应 bory-ui/src/views/pmc/<page>/index.vue。
-- 权限串命名沿用库内 模块:实体:动作 惯例（pmc:demand:list 等）。
-- 说明：MRP 的 4 个页面挂在「生产管理」(menu_id=3200) 下，仓库内无其种子 SQL（只存在于运行库）；
--       PMC 独立成顶级目录，不改动生产管理下任何既有菜单行。
-- ============================================================================

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '生产计划管理', 0, 17, 'pmc', NULL, NULL, '', 1, 0, 'M', '0', '0', '', 'component', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 0 AND path = 'pmc');

SET @pmc_dir_id = (SELECT menu_id FROM sys_menu WHERE parent_id = 0 AND path = 'pmc' LIMIT 1);

-- 需求池
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求池', @pmc_dir_id, 10, 'demand', 'pmc/demand/index', NULL, '', 1, 0, 'C', '0', '0', 'pmc:demand:list', 'list', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'demand');
SET @page_demand := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'demand' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求查询', @page_demand, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:demand:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_demand IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_demand AND perms = 'pmc:demand:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求新增', @page_demand, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:demand:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_demand IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_demand AND perms = 'pmc:demand:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求修改', @page_demand, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:demand:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_demand IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_demand AND perms = 'pmc:demand:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求删除', @page_demand, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:demand:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_demand IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_demand AND perms = 'pmc:demand:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '从销售订单导入', @page_demand, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:demand:import', '#', 'admin', NOW()
FROM DUAL WHERE @page_demand IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_demand AND perms = 'pmc:demand:import');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '需求关闭', @page_demand, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:demand:close', '#', 'admin', NOW()
FROM DUAL WHERE @page_demand IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_demand AND perms = 'pmc:demand:close');

-- 主生产计划 MPS
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '主生产计划', @pmc_dir_id, 20, 'mps', 'pmc/mps/index', NULL, '', 1, 0, 'C', '0', '0', 'pmc:mps:list', 'chart', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'mps');
SET @page_mps := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'mps' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT 'MPS查询', @page_mps, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_mps IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_mps AND perms = 'pmc:mps:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT 'MPS新增', @page_mps, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_mps IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_mps AND perms = 'pmc:mps:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT 'MPS修改', @page_mps, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_mps IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_mps AND perms = 'pmc:mps:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT 'MPS删除', @page_mps, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_mps IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_mps AND perms = 'pmc:mps:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '净需求运算', @page_mps, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:calc', '#', 'admin', NOW()
FROM DUAL WHERE @page_mps IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_mps AND perms = 'pmc:mps:calc');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT 'MPS审核', @page_mps, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:mps:approve', '#', 'admin', NOW()
FROM DUAL WHERE @page_mps IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_mps AND perms = 'pmc:mps:approve');

-- 生产排程
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '生产排程', @pmc_dir_id, 30, 'schedule', 'pmc/schedule/index', NULL, '', 1, 0, 'C', '0', '0', 'pmc:schedule:list', 'time-range', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'schedule');
SET @page_schedule := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'schedule' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '排程查询', @page_schedule, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:schedule:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_schedule IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_schedule AND perms = 'pmc:schedule:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '排程新增', @page_schedule, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:schedule:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_schedule IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_schedule AND perms = 'pmc:schedule:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '排程修改', @page_schedule, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:schedule:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_schedule IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_schedule AND perms = 'pmc:schedule:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '排程删除', @page_schedule, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:schedule:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_schedule IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_schedule AND perms = 'pmc:schedule:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '排程发布', @page_schedule, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:schedule:publish', '#', 'admin', NOW()
FROM DUAL WHERE @page_schedule IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_schedule AND perms = 'pmc:schedule:publish');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '排程建工单', @page_schedule, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:schedule:createOrder', '#', 'admin', NOW()
FROM DUAL WHERE @page_schedule IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_schedule AND perms = 'pmc:schedule:createOrder');

-- 工作日历
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '工作日历', @pmc_dir_id, 40, 'calendar', 'pmc/calendar/index', NULL, '', 1, 0, 'C', '0', '0', 'pmc:calendar:list', 'date', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'calendar');
SET @page_calendar := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'calendar' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '日历查询', @page_calendar, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:calendar:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_calendar IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_calendar AND perms = 'pmc:calendar:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '日历新增', @page_calendar, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:calendar:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_calendar IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_calendar AND perms = 'pmc:calendar:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '日历修改', @page_calendar, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:calendar:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_calendar IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_calendar AND perms = 'pmc:calendar:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '日历删除', @page_calendar, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:calendar:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_calendar IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_calendar AND perms = 'pmc:calendar:remove');

-- 齐套检查
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '齐套检查', @pmc_dir_id, 50, 'kit', 'pmc/kit/index', NULL, '', 1, 0, 'C', '0', '0', 'pmc:kit:list', 'checked', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'kit');
SET @page_kit := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'kit' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '齐套查询', @page_kit, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:kit:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_kit IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_kit AND perms = 'pmc:kit:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '执行齐套模拟', @page_kit, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:kit:run', '#', 'admin', NOW()
FROM DUAL WHERE @page_kit IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_kit AND perms = 'pmc:kit:run');

-- 计划跟踪
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '计划跟踪', @pmc_dir_id, 60, 'monitor', 'pmc/monitor/index', NULL, 'PmcMonitor', 1, 0, 'C', '0', '0', 'pmc:monitor:list', 'monitor', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'monitor');
SET @page_monitor := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'monitor' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '跟踪查询', @page_monitor, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:monitor:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_monitor IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_monitor AND perms = 'pmc:monitor:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '生成执行快照', @page_monitor, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:monitor:snapshot', '#', 'admin', NOW()
FROM DUAL WHERE @page_monitor IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_monitor AND perms = 'pmc:monitor:snapshot');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '预警处理', @page_monitor, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:monitor:handle', '#', 'admin', NOW()
FROM DUAL WHERE @page_monitor IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_monitor AND perms = 'pmc:monitor:handle');

-- 计划变更
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '计划变更', @pmc_dir_id, 70, 'change', 'pmc/change/index', NULL, 'PmcChange', 1, 0, 'C', '0', '0', 'pmc:change:list', 'edit-pen', 'admin', NOW()
FROM DUAL WHERE @pmc_dir_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'change');
SET @page_change := (SELECT menu_id FROM sys_menu WHERE parent_id = @pmc_dir_id AND path = 'change' LIMIT 1);
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '变更查询', @page_change, 1, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:change:query', '#', 'admin', NOW()
FROM DUAL WHERE @page_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_change AND perms = 'pmc:change:query');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '变更新增', @page_change, 2, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:change:add', '#', 'admin', NOW()
FROM DUAL WHERE @page_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_change AND perms = 'pmc:change:add');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '变更修改', @page_change, 3, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:change:edit', '#', 'admin', NOW()
FROM DUAL WHERE @page_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_change AND perms = 'pmc:change:edit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '变更删除', @page_change, 4, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:change:remove', '#', 'admin', NOW()
FROM DUAL WHERE @page_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_change AND perms = 'pmc:change:remove');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '变更审核', @page_change, 5, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:change:audit', '#', 'admin', NOW()
FROM DUAL WHERE @page_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_change AND perms = 'pmc:change:audit');
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time)
SELECT '变更生效', @page_change, 6, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'pmc:change:apply', '#', 'admin', NOW()
FROM DUAL WHERE @page_change IS NOT NULL AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = @page_change AND perms = 'pmc:change:apply');
