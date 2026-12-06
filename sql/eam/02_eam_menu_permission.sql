-- =====================================================================
-- 设备管理系统（EAM）V1.0 —— 菜单/按钮/字典/编码规则种子
-- 幂等：新增均带 WHERE NOT EXISTS 守卫；菜单不硬编码 menu_id；迁移变量匹配首轮即清空，可重复执行
-- 执行方式：建议在维护窗口串行执行一次（sys_menu/sys_dict 无 perms/值唯一约束，避免并发双写）
-- 迁移边界：历史库若存在多个点检/维修 C 菜单，仅规范 list 菜单（asset:repair:list / asset:inspectionRecord:list）改挂 EAM 目录，
--          其余行仅改 perms（保留原树位置），是否隐藏由其原页面下线情况人工决定
-- 执行前备份：sys_menu / sys_role_menu / sys_dict_type / sys_dict_data / sys_number_rule / sys_number_rule_segment
-- =====================================================================

-- 1. 一级目录「设备管理」
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备管理', 0, 60, 'eam', NULL, 1, 0, 'M', '0', '0', NULL, 'tool', 'admin', SYSDATE(), 'EAM设备管理目录'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE path = 'eam' AND menu_type = 'M' AND parent_id = 0);

SET @eam_dir_id := (SELECT menu_id FROM sys_menu WHERE path = 'eam' AND menu_type = 'M' AND parent_id = 0 LIMIT 1);

-- 2. 资产原点检/维修菜单就地迁移（必须先于新增：保留 menu_id → sys_role_menu 授权不丢失）
-- 2.1 维修：规范 C 菜单改挂 EAM 目录并更新路由/权限前缀（menu_name 按 spec 7.1 保持原值）
UPDATE sys_menu SET parent_id = @eam_dir_id, order_num = 3, path = 'repair', component = 'eam/repair/index',
       perms = REPLACE(perms, 'asset:repair', 'eam:repair'), update_by = 'admin', update_time = SYSDATE()
WHERE perms = 'asset:repair:list' AND menu_type = 'C';

-- 其余维修行（F 按钮或非规范 C 菜单）仅改 perms，保留原 parent_id/路由
UPDATE sys_menu SET perms = REPLACE(perms, 'asset:repair', 'eam:repair'),
       update_by = 'admin', update_time = SYSDATE()
WHERE perms LIKE 'asset:repair%';

-- 2.2 点检：同上
UPDATE sys_menu SET parent_id = @eam_dir_id, order_num = 4, path = 'inspection', component = 'eam/inspection/index',
       perms = REPLACE(perms, 'asset:inspection', 'eam:inspection'), update_by = 'admin', update_time = SYSDATE()
WHERE perms = 'asset:inspectionRecord:list' AND menu_type = 'C';

UPDATE sys_menu SET perms = REPLACE(perms, 'asset:inspection', 'eam:inspection'),
       update_by = 'admin', update_time = SYSDATE()
WHERE perms LIKE 'asset:inspection%';

-- 2.3 隐藏已下线页面的历史残留菜单（asset/inspection、asset/repair 前端页面已下线；
--     非规范 perms 的历史行不会被 2.1/2.2 迁移，统一置为隐藏，避免菜单点击 404）
UPDATE sys_menu SET visible = '1', update_by = 'admin', update_time = SYSDATE()
WHERE menu_type = 'C' AND component IN ('asset/inspection/index', 'asset/repair/index');

-- 3. 七个二级菜单（组件路径 eam/<module>/index；已迁移同名 perms 时自动跳过）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备工作台', @eam_dir_id, 1, 'dashboard', 'eam/dashboard/index', 1, 0, 'C', '0', '0', 'eam:dashboard:view', 'dashboard', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:dashboard:view' AND menu_type = 'C');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备档案', @eam_dir_id, 2, 'archive', 'eam/archive/index', 1, 0, 'C', '0', '0', 'eam:equipment:list', 'build', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:equipment:list' AND menu_type = 'C');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '维修管理', @eam_dir_id, 3, 'repair', 'eam/repair/index', 1, 0, 'C', '0', '0', 'eam:repair:list', 'bug', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:repair:list' AND menu_type = 'C');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检管理', @eam_dir_id, 4, 'inspection', 'eam/inspection/index', 1, 0, 'C', '0', '0', 'eam:inspectionRecord:list', 'eye-open', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:inspectionRecord:list' AND menu_type = 'C');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '保养管理', @eam_dir_id, 5, 'maintenance', 'eam/maintenance/index', 1, 0, 'C', '0', '0', 'eam:maintenance:list', 'date', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:maintenance:list' AND menu_type = 'C');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '校准管理', @eam_dir_id, 6, 'calibration', 'eam/calibration/index', 1, 0, 'C', '0', '0', 'eam:calibration:list', 'skill', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:calibration:list' AND menu_type = 'C');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备统计', @eam_dir_id, 7, 'statistics', 'eam/statistics/index', 1, 0, 'C', '0', '0', 'eam:statistics:view', 'chart', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'eam:statistics:view' AND menu_type = 'C');

-- 4. 按钮权限（F 类型，挂对应二级菜单；按 spec 3.5 逐项展开）
-- 4.1 设备档案
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备查询', m.menu_id, 1, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备新增', m.menu_id, 2, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备修改', m.menu_id, 3, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备删除', m.menu_id, 4, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备导出', m.menu_id, 5, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:export', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:export');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '设备引入', m.menu_id, 6, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:import', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:import');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '同步快照', m.menu_id, 7, '', NULL, 1, 0, 'F', '0', '0', 'eam:equipment:sync', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:equipment:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:equipment:sync');

-- 4.2 点检（模板/项目/记录，统一挂点检管理菜单下；template/item 无独立菜单，list 也以 F 按钮落地）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检模板列表', m.menu_id, 1, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:list', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionTemplate:list');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检模板查询', m.menu_id, 2, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionTemplate:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检模板新增', m.menu_id, 3, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionTemplate:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检模板修改', m.menu_id, 4, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionTemplate:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检模板删除', m.menu_id, 5, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionTemplate:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionTemplate:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检项目列表', m.menu_id, 6, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionItem:list', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionItem:list');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检项目查询', m.menu_id, 7, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionItem:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionItem:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检项目新增', m.menu_id, 8, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionItem:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionItem:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检项目修改', m.menu_id, 9, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionItem:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionItem:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检项目删除', m.menu_id, 10, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionItem:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionItem:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检记录查询', m.menu_id, 11, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionRecord:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionRecord:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检记录新增', m.menu_id, 12, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionRecord:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionRecord:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检记录修改', m.menu_id, 13, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionRecord:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionRecord:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '点检记录删除', m.menu_id, 14, '', NULL, 1, 0, 'F', '0', '0', 'eam:inspectionRecord:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:inspectionRecord:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:inspectionRecord:remove');

-- 4.3 维修
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '维修查询', m.menu_id, 1, '', NULL, 1, 0, 'F', '0', '0', 'eam:repair:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:repair:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:repair:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '维修报修', m.menu_id, 2, '', NULL, 1, 0, 'F', '0', '0', 'eam:repair:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:repair:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:repair:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '开始维修', m.menu_id, 3, '', NULL, 1, 0, 'F', '0', '0', 'eam:repair:start', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:repair:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:repair:start');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '维修完结', m.menu_id, 4, '', NULL, 1, 0, 'F', '0', '0', 'eam:repair:complete', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:repair:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:repair:complete');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '无法修复', m.menu_id, 5, '', NULL, 1, 0, 'F', '0', '0', 'eam:repair:unrepairable', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:repair:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:repair:unrepairable');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '备件登记', m.menu_id, 6, '', NULL, 1, 0, 'F', '0', '0', 'eam:repair:part', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:repair:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:repair:part');

-- 4.4 保养
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '保养查询', m.menu_id, 1, '', NULL, 1, 0, 'F', '0', '0', 'eam:maintenance:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:maintenance:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:maintenance:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '保养新增', m.menu_id, 2, '', NULL, 1, 0, 'F', '0', '0', 'eam:maintenance:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:maintenance:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:maintenance:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '保养修改', m.menu_id, 3, '', NULL, 1, 0, 'F', '0', '0', 'eam:maintenance:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:maintenance:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:maintenance:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '保养删除', m.menu_id, 4, '', NULL, 1, 0, 'F', '0', '0', 'eam:maintenance:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:maintenance:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:maintenance:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '开始执行', m.menu_id, 5, '', NULL, 1, 0, 'F', '0', '0', 'eam:maintenance:start', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:maintenance:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:maintenance:start');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '保养完工', m.menu_id, 6, '', NULL, 1, 0, 'F', '0', '0', 'eam:maintenance:complete', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:maintenance:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:maintenance:complete');

-- 4.5 校准
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '校准查询', m.menu_id, 1, '', NULL, 1, 0, 'F', '0', '0', 'eam:calibration:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:calibration:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:calibration:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '校准新增', m.menu_id, 2, '', NULL, 1, 0, 'F', '0', '0', 'eam:calibration:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:calibration:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:calibration:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '校准修改', m.menu_id, 3, '', NULL, 1, 0, 'F', '0', '0', 'eam:calibration:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:calibration:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:calibration:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '校准删除', m.menu_id, 4, '', NULL, 1, 0, 'F', '0', '0', 'eam:calibration:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:calibration:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:calibration:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '校准续期', m.menu_id, 5, '', NULL, 1, 0, 'F', '0', '0', 'eam:calibration:renew', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m WHERE m.perms = 'eam:calibration:list' AND m.menu_type = 'C'
  AND NOT EXISTS (SELECT 1 FROM sys_menu x WHERE x.perms = 'eam:calibration:renew');

-- 5. 字典（3 个类型 + 14 项）
-- 5.1 设备状态 erp_eam_equipment_status
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '设备状态', 'erp_eam_equipment_status', '0', 'admin', SYSDATE(), 'EAM设备状态'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_equipment_status');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '正常运行', 'RUNNING', 'erp_eam_equipment_status', 'success', 'Y', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'RUNNING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '待机停用', 'STANDBY', 'erp_eam_equipment_status', 'info', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'STANDBY');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '故障维修', 'REPAIRING', 'erp_eam_equipment_status', 'warning', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'REPAIRING');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '计划保养', 'MAINTENANCE', 'erp_eam_equipment_status', 'primary', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'MAINTENANCE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '已报废', 'SCRAPPED', 'erp_eam_equipment_status', 'danger', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_equipment_status' AND dict_value = 'SCRAPPED');

-- 5.2 保养级别 erp_eam_maintenance_level
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '保养级别', 'erp_eam_maintenance_level', '0', 'admin', SYSDATE(), 'EAM保养级别'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_maintenance_level');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '一级保养', 'LEVEL_1', 'erp_eam_maintenance_level', 'info', 'Y', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_maintenance_level' AND dict_value = 'LEVEL_1');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '二级保养', 'LEVEL_2', 'erp_eam_maintenance_level', 'warning', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_maintenance_level' AND dict_value = 'LEVEL_2');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '年度大修', 'OVERHAUL', 'erp_eam_maintenance_level', 'danger', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_maintenance_level' AND dict_value = 'OVERHAUL');

-- 5.3 故障类型 erp_eam_fault_type
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '故障类型', 'erp_eam_fault_type', '0', 'admin', SYSDATE(), 'EAM故障类型'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_eam_fault_type');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '机械', 'MECHANICAL', 'erp_eam_fault_type', 'default', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'MECHANICAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '电气', 'ELECTRICAL', 'erp_eam_fault_type', 'default', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'ELECTRICAL');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '液压', 'HYDRAULIC', 'erp_eam_fault_type', 'default', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'HYDRAULIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 4, '气动', 'PNEUMATIC', 'erp_eam_fault_type', 'default', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'PNEUMATIC');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 5, '软件', 'SOFTWARE', 'erp_eam_fault_type', 'default', 'N', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'SOFTWARE');
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 6, '其他', 'OTHER', 'erp_eam_fault_type', 'default', 'Y', '0', 'admin', SYSDATE(), NULL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_eam_fault_type' AND dict_value = 'OTHER');

-- 6. 编码规则种子（EAM_MAINTENANCE / EAM_INSPECTION：MONTHLY 重置，5 位流水）
-- 6.1 EAM_MAINTENANCE（PM + yyyyMM + 5 位）
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config,
    reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max,
    overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT UUID_SHORT(), 'EAM_MAINTENANCE', '设备保养任务号', 'EAM_MAINTENANCE', 1, 100, NULL,
    'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'PM+yyyyMM+5位流水',
    'admin', SYSDATE(), 'admin', SYSDATE(), '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'EAM_MAINTENANCE' AND version = 1);

INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S1', '固定前缀', 'FIXED', 'PM', NULL, NULL, NULL, 1, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_MAINTENANCE' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S2', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 2, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_MAINTENANCE' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 3, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_MAINTENANCE' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S9');

-- 6.2 EAM_INSPECTION（INSP + yyyyMM + 5 位）
INSERT INTO sys_number_rule (id, rule_code, rule_name, business_type, version, priority, condition_config,
    reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length, sequence_max,
    overflow_policy, effective_time, expire_time, status, remark, create_by, create_time, update_by, update_time, del_flag)
SELECT UUID_SHORT(), 'EAM_INSPECTION', '设备点检单号', 'EAM_INSPECTION', 1, 100, NULL,
    'MONTHLY', 'GLOBAL', NULL, 1, 1, 5, NULL, 'ERROR', NULL, NULL, 1, 'INSP+yyyyMM+5位流水',
    'admin', SYSDATE(), 'admin', SYSDATE(), '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule WHERE rule_code = 'EAM_INSPECTION' AND version = 1);

INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S1', '固定前缀', 'FIXED', 'INSP', NULL, NULL, NULL, 1, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_INSPECTION' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S1');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S2', '日期段', 'DATE', NULL, NULL, 'yyyyMM', NULL, 2, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_INSPECTION' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S2');
INSERT INTO sys_number_rule_segment (id, rule_id, segment_code, segment_name, segment_type, segment_value,
    source_field, format_pattern, mapping_config, segment_order, enabled, remark)
SELECT UUID_SHORT(), nr.id, 'S9', '流水号', 'SEQUENCE', NULL, NULL, NULL, NULL, 3, 1, NULL
FROM sys_number_rule nr WHERE nr.rule_code = 'EAM_INSPECTION' AND nr.version = 1 AND nr.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = nr.id AND s.segment_code = 'S9');

-- 7. 回滚（人工按需执行；执行前先备份 sys_menu / sys_role_menu / sys_dict_* / sys_number_*）
-- 7.1 不可执行占位（parent_id/order_num 原值迁移后已丢失，无法自动还原）
--     回滚必须依赖迁移前备份：建议迁移前 CREATE TABLE bak_sys_menu_YYYYMMDD AS SELECT * FROM sys_menu;
--     （sys_role_menu 同理），回滚时按备份行恢复 parent_id/order_num/path/component/perms。
-- 7.1 迁移还原（仅当原点检/维修菜单存在）：规范 C 菜单还原路由，其余行仅还原 perms
-- UPDATE sys_menu SET parent_id = <原目录ID>, order_num = <原序号>, path = 'inspection', component = 'asset/inspection/index',
--   perms = REPLACE(perms,'eam:inspection','asset:inspection'), update_time = SYSDATE()
--   WHERE perms = 'eam:inspectionRecord:list' AND menu_type = 'C';
-- UPDATE sys_menu SET perms = REPLACE(perms,'eam:inspection','asset:inspection'), update_time = SYSDATE()
--   WHERE perms LIKE 'eam:inspection%';
-- UPDATE sys_menu SET parent_id = <原目录ID>, order_num = <原序号>, path = 'repair', component = 'asset/repair/index',
--   perms = REPLACE(perms,'eam:repair','asset:repair'), update_time = SYSDATE()
--   WHERE perms = 'eam:repair:list' AND menu_type = 'C';
-- UPDATE sys_menu SET perms = REPLACE(perms,'eam:repair','asset:repair'), update_time = SYSDATE()
--   WHERE perms LIKE 'eam:repair%';
-- 7.2 删除本脚本新建的菜单及其角色授权（含兜底插入的 C/F 按钮与目录）
-- DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms LIKE 'eam:%' OR (path = 'eam' AND parent_id = 0 AND menu_type = 'M'));
-- DELETE FROM sys_menu WHERE perms LIKE 'eam:%' OR (path = 'eam' AND parent_id = 0 AND menu_type = 'M');
-- 7.3 编码引擎：先清日志/流水/片段，再删规则
-- DELETE FROM sys_number_log WHERE rule_id IN (SELECT id FROM sys_number_rule WHERE rule_code IN ('EAM_MAINTENANCE','EAM_INSPECTION'));
-- DELETE FROM sys_number_sequence WHERE rule_id IN (SELECT id FROM sys_number_rule WHERE rule_code IN ('EAM_MAINTENANCE','EAM_INSPECTION'));
-- DELETE FROM sys_number_rule_segment WHERE rule_id IN (SELECT id FROM sys_number_rule WHERE rule_code IN ('EAM_MAINTENANCE','EAM_INSPECTION'));
-- DELETE FROM sys_number_rule WHERE rule_code IN ('EAM_MAINTENANCE','EAM_INSPECTION');
-- 7.4 字典：先数据后类型
-- DELETE FROM sys_dict_data WHERE dict_type IN ('erp_eam_equipment_status','erp_eam_maintenance_level','erp_eam_fault_type');
-- DELETE FROM sys_dict_type WHERE dict_type IN ('erp_eam_equipment_status','erp_eam_maintenance_level','erp_eam_fault_type');
