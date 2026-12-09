-- ============================================================================
-- 制造业 ERP 项目管理 V2 —— 菜单重构（幂等：按 menu_id 守卫）
--
-- IA：项目驾驶舱 / 项目档案 / 计划与任务 / 预算与成本 / 质量与风险 / 项目文件中心 / 项目基础配置
-- 说明：
--   1) 根菜单 3761 路径 pm → project；
--   2) 原有一级页面行改为隐藏（visible='1'，仍注册路由，F 按钮权限行保留）；
--   3) 研发管理 / 试制品质 两个既有页面不在本次 IA 中重排，保留为一级菜单；
--   4) 项目工作台详情（/project/detail/:id）以隐藏菜单注册路由，供列表/驾驶舱跳转。
-- ============================================================================

-- 根路径迁移
UPDATE sys_menu
SET path = 'project', update_by = 'admin', update_time = NOW()
WHERE menu_id = 3761;

-- 隐藏已由新 IA 承接的旧页面（route_name 为空的旧页面仍会被注册为 hidden 路由）
UPDATE sys_menu
SET visible = '1', update_by = 'admin', update_time = NOW()
WHERE menu_id IN (3762, 3763, 3770, 3780, 3787, 3794, 3810, 3835, 3816, 3823, 3830);

-- ---------------------------------------------------------------------------
-- 项目驾驶舱（一级 C）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3910, '项目驾驶舱', 3761, 10, 'dashboard', 'project/dashboard/index', NULL, 'ProjectDashboard', 1, 0, 'C', '0', '0', 'pm:workbench:view', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3910);

-- ---------------------------------------------------------------------------
-- 项目档案（M）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3900, '项目档案', 3761, 20, 'archive', NULL, NULL, 'ProjectArchive', 1, 0, 'M', '0', '0', '', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3900);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3901, '项目列表', 3900, 1, 'list', 'project/project/index', NULL, 'ProjectList', 1, 0, 'C', '0', '0', 'pm:project:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3901);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3902, '项目成员', 3900, 2, 'member', 'project/member/index', NULL, 'ProjectMember', 1, 0, 'C', '0', '0', 'pm:project:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3902);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3903, '项目变更记录', 3900, 3, 'change', 'pm/change/index', NULL, 'ProjectChangeList', 1, 0, 'C', '0', '0', 'pm:project:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3903);

-- ---------------------------------------------------------------------------
-- 计划与任务（M）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3911, '计划与任务', 3761, 30, 'plan', NULL, NULL, 'ProjectPlan', 1, 0, 'M', '0', '0', '', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3911);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3912, '项目阶段', 3911, 1, 'phase', 'project/phase/index', NULL, 'ProjectPhase', 1, 0, 'C', '0', '0', 'pm:project:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3912);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3913, '项目任务', 3911, 2, 'task', 'project/task/index', NULL, 'ProjectTask', 1, 0, 'C', '0', '0', 'pm:task:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3913);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3914, '甘特图', 3911, 3, 'gantt', 'project/task/gantt/index', NULL, 'ProjectGantt', 1, 0, 'C', '0', '0', 'pm:task:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3914);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3915, '我的任务', 3911, 4, 'my', 'project/task/my/index', NULL, 'ProjectMyTask', 1, 0, 'C', '0', '0', 'pm:task:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3915);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3916, '工时登记', 3911, 5, 'worklog', 'project/worklog/index', NULL, 'ProjectWorklog', 1, 0, 'C', '0', '0', 'pm:task:worklog', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3916);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3917, '任务操作记录', 3911, 6, 'task-log', 'project/task/log/index', NULL, 'ProjectTaskLog', 1, 0, 'C', '0', '0', 'pm:task:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3917);

-- ---------------------------------------------------------------------------
-- 预算与成本（M）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3920, '预算与成本', 3761, 40, 'finance', NULL, NULL, 'ProjectFinance', 1, 0, 'M', '0', '0', '', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3920);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3921, '项目预算', 3920, 1, 'budget', 'pm/budget/index', NULL, 'ProjectBudgetHub', 1, 0, 'C', '0', '0', 'pm:budget:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3921);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3922, '项目成本', 3920, 2, 'cost', 'pm/cost/index', NULL, 'ProjectCostHub', 1, 0, 'C', '0', '0', 'pm:cost:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3922);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3923, '预算执行分析', 3920, 3, 'analysis', 'project/budget/analysis/index', NULL, 'ProjectBudgetAnalysis', 1, 0, 'C', '0', '0', 'pm:budget:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3923);

-- ---------------------------------------------------------------------------
-- 质量与风险（M）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3930, '质量与风险', 3761, 50, 'quality', NULL, NULL, 'ProjectQuality', 1, 0, 'M', '0', '0', '', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3930);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3931, '项目问题', 3930, 1, 'issue', 'pm/issue/index', NULL, 'ProjectIssueHub', 1, 0, 'C', '0', '0', 'pm:issue:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3931);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3932, '项目需求', 3930, 2, 'requirement', 'pm/requirement/index', NULL, 'ProjectRequirementHub', 1, 0, 'C', '0', '0', 'pm:requirement:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3932);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3933, '项目交付物', 3930, 3, 'deliverable', 'pm/deliverable/index', NULL, 'ProjectDeliverableHub', 1, 0, 'C', '0', '0', 'pm:deliverable:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3933);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3934, '阶段关卡检查', 3930, 4, 'gate', 'project/gate/index', NULL, 'ProjectGate', 1, 0, 'C', '0', '0', 'pm:project:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3934);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3935, '项目结项', 3930, 5, 'closure', 'pm/closure/index', NULL, 'ProjectClosureHub', 1, 0, 'C', '0', '0', 'pm:closure:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3935);

-- ---------------------------------------------------------------------------
-- 项目文件中心（一级 C；目录/版本/权限/操作记录在该页内以页签承载）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3940, '项目文件中心', 3761, 60, 'files', 'pm/file/index', NULL, 'ProjectFileHub', 1, 0, 'C', '0', '0', 'pm:file:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3940);

-- ---------------------------------------------------------------------------
-- 项目基础配置（M）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3950, '项目基础配置', 3761, 70, 'setting', NULL, NULL, 'ProjectSettings', 1, 0, 'M', '0', '0', '', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3950);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3951, '项目类型', 3950, 1, 'type', 'project/setting/type/index', NULL, 'ProjectTypeSetting', 1, 0, 'C', '0', '0', 'system:dict:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3951);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3952, '任务分类', 3950, 2, 'task-category', 'project/setting/task-category/index', NULL, 'ProjectTaskCategory', 1, 0, 'C', '0', '0', 'system:dict:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3952);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3953, '交付物分类', 3950, 3, 'deliverable-category', 'project/setting/deliverable-category/index', NULL, 'ProjectDeliverableCategory', 1, 0, 'C', '0', '0', 'system:dict:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3953);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3954, '项目编码规则', 3950, 4, 'serial', 'project/setting/serial/index', NULL, 'ProjectSerialSetting', 1, 0, 'C', '0', '0', 'system:number:list', '#', 'admin', NOW(), NULL, NULL, 'PM V2'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3954);

-- ---------------------------------------------------------------------------
-- 项目工作台详情（隐藏路由：/project/detail/:id）
-- ---------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 3960, '项目工作台', 3761, 99, 'detail/:id', 'project/project/detail/index', NULL, 'ProjectWorkbench', 1, 0, 'C', '1', '0', 'pm:project:query', '#', 'admin', NOW(), NULL, NULL, 'PM V2 隐藏详情路由'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3960);
