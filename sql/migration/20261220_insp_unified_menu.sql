-- 20261220_insp_unified_menu.sql
-- 统一巡检/点检/EAM保养引擎菜单与权限增量：
--   * GAD 行政管理(4653) 新增 4 个页面：巡检基础库/巡检计划/巡检任务/巡检整改；
--   * EAM 设备管理父目录（动态取旧保养菜单 3672 的 parent_id）新增 3 个页面：保养标准/保养计划/保养工单；
--   * 按钮权限与 InspPermissions 权限码一一对应。旧菜单/权限不删除不改动。
-- 幂等：按 menu_id 判存在；角色授权按 (role_id, menu_id) 判存在。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7901 AND 7928;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7901 AND 7928;
SET NAMES utf8mb4;

-- ============ 1) 菜单与按钮 ============
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7901, '巡检基础库', 4653, 41, 'inspection-library', 'gad/insp/library/index', NULL, 1,
       0, 'C', '0', '0', 'gad:insp:library:list', '#', 'admin', NOW(), '', NULL, '统一巡检引擎基础库（项目/模板/接口配置/对象配置）'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7901);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7902, '巡检计划', 4653, 42, 'inspection-plan', 'gad/insp/plan/index', NULL, 1,
       0, 'C', '0', '0', 'gad:insp:plan:list', '#', 'admin', NOW(), '', NULL, '统一巡检计划与排程'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7902);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7903, '巡检任务', 4653, 43, 'inspection-task', 'gad/insp/task/index', NULL, 1,
       0, 'C', '0', '0', 'gad:insp:task:list', '#', 'admin', NOW(), '', NULL, '统一巡检任务执行与验收'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7903);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7904, '巡检整改', 4653, 44, 'inspection-rectification', 'gad/insp/rectification/index', NULL, 1,
       0, 'C', '0', '0', 'gad:insp:rectification:list', '#', 'admin', NOW(), '', NULL, '统一巡检/保养异常整改'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7904);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7905, '巡检基础库编辑', 7901, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:library:edit', '#', 'admin', NOW(), '', NULL, '项目/模板/接口配置/对象配置维护'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7905);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7906, '巡检计划编辑', 7902, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:plan:edit', '#', 'admin', NOW(), '', NULL, '巡检计划新增/修改/启停/对象与排程维护'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7906);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7907, '巡检计划生成', 7902, 2, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:plan:generate', '#', 'admin', NOW(), '', NULL, '手工/到期生成巡检任务'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7907);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7908, '巡检任务详情', 7903, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:task:query', '#', 'admin', NOW(), '', NULL, '巡检任务详情查询'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7908);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7909, '巡检任务执行', 7903, 2, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:task:execute', '#', 'admin', NOW(), '', NULL, '巡检任务开始/录入/提交/取消'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7909);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7910, '巡检任务验收', 7903, 3, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:task:accept', '#', 'admin', NOW(), '', NULL, '巡检任务验收'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7910);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7911, '整改查询', 7904, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:rectification:query', '#', 'admin', NOW(), '', NULL, '整改单详情查询'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7911);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7912, '整改指派', 7904, 2, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:rectification:assign', '#', 'admin', NOW(), '', NULL, '整改责任人指派'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7912);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7913, '整改处理', 7904, 3, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:rectification:handle', '#', 'admin', NOW(), '', NULL, '整改进度更新与附件登记'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7913);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7914, '整改提交复查', 7904, 4, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:rectification:submit', '#', 'admin', NOW(), '', NULL, '整改完成提交复查'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7914);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7915, '整改复查', 7904, 5, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:rectification:review', '#', 'admin', NOW(), '', NULL, '整改复查通过或退回'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7915);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7916, '整改取消', 7904, 6, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:rectification:cancel', '#', 'admin', NOW(), '', NULL, '整改单取消'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7916);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7921, '保养标准', COALESCE((SELECT parent_id FROM sys_menu WHERE menu_id = 3672), 0), 21, 'maint-standard', 'gad/eam/maint/standard/index', NULL, 1,
       0, 'C', '0', '0', 'gad:eam:maint:list', '#', 'admin', NOW(), '', NULL, 'EAM 设备保养标准与项目'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7921);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7922, '保养计划', COALESCE((SELECT parent_id FROM sys_menu WHERE menu_id = 3672), 0), 22, 'maint-plan', 'gad/eam/maint/plan/index', NULL, 1,
       0, 'C', '0', '0', 'gad:eam:maint:list', '#', 'admin', NOW(), '', NULL, 'EAM 设备保养计划与设备'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7922);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7923, '保养工单', COALESCE((SELECT parent_id FROM sys_menu WHERE menu_id = 3672), 0), 23, 'maint-task', 'gad/eam/maint/task/index', NULL, 1,
       0, 'C', '0', '0', 'gad:eam:maint:list', '#', 'admin', NOW(), '', NULL, 'EAM 设备保养工单执行与验收'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7923);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7924, '保养详情查询', 7921, 1, NULL, NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:eam:maint:query', '#', 'admin', NOW(), '', NULL, '保养标准/计划/工单详情查询'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7924);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7925, '保养编辑', 7921, 2, NULL, NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:eam:maint:edit', '#', 'admin', NOW(), '', NULL, '保养标准/计划维护'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7925);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7926, '保养计划生成', 7922, 1, NULL, NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:eam:maint:generate', '#', 'admin', NOW(), '', NULL, '保养计划生成工单'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7926);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7927, '保养任务执行', 7923, 1, NULL, NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:eam:maint:execute', '#', 'admin', NOW(), '', NULL, '保养工单开始/录入/物料人工/完工/取消'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7927);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7928, '保养任务验收', 7923, 2, NULL, NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:eam:maint:accept', '#', 'admin', NOW(), '', NULL, '保养工单验收'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7928);

-- ============ 2) 角色授权（沿用旧巡检/保养/设备菜单授权角色 + 管理员角色1） ============
-- GAD 统一巡检: 沿用拥有旧菜单 3671,5271 的角色
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN (
    SELECT 7901 AS menu_id
    UNION ALL SELECT 7902 AS menu_id
    UNION ALL SELECT 7903 AS menu_id
    UNION ALL SELECT 7904 AS menu_id
    UNION ALL SELECT 7905 AS menu_id
    UNION ALL SELECT 7906 AS menu_id
    UNION ALL SELECT 7907 AS menu_id
    UNION ALL SELECT 7908 AS menu_id
    UNION ALL SELECT 7909 AS menu_id
    UNION ALL SELECT 7910 AS menu_id
    UNION ALL SELECT 7911 AS menu_id
    UNION ALL SELECT 7912 AS menu_id
    UNION ALL SELECT 7913 AS menu_id
    UNION ALL SELECT 7914 AS menu_id
    UNION ALL SELECT 7915 AS menu_id
    UNION ALL SELECT 7916 AS menu_id
) n
WHERE rm.menu_id IN (3671,5271)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id
FROM (
    SELECT 7901 AS menu_id UNION ALL SELECT 7902 AS menu_id UNION ALL SELECT 7903 AS menu_id UNION ALL SELECT 7904 AS menu_id UNION ALL SELECT 7905 AS menu_id UNION ALL SELECT 7906 AS menu_id UNION ALL SELECT 7907 AS menu_id UNION ALL SELECT 7908 AS menu_id UNION ALL SELECT 7909 AS menu_id UNION ALL SELECT 7910 AS menu_id UNION ALL SELECT 7911 AS menu_id UNION ALL SELECT 7912 AS menu_id UNION ALL SELECT 7913 AS menu_id UNION ALL SELECT 7914 AS menu_id UNION ALL SELECT 7915 AS menu_id UNION ALL SELECT 7916 AS menu_id
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id);

-- EAM 保养: 沿用拥有旧菜单 3671,3672 的角色
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN (
    SELECT 7921 AS menu_id
    UNION ALL SELECT 7922 AS menu_id
    UNION ALL SELECT 7923 AS menu_id
    UNION ALL SELECT 7924 AS menu_id
    UNION ALL SELECT 7925 AS menu_id
    UNION ALL SELECT 7926 AS menu_id
    UNION ALL SELECT 7927 AS menu_id
    UNION ALL SELECT 7928 AS menu_id
) n
WHERE rm.menu_id IN (3671,3672)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id
FROM (
    SELECT 7921 AS menu_id UNION ALL SELECT 7922 AS menu_id UNION ALL SELECT 7923 AS menu_id UNION ALL SELECT 7924 AS menu_id UNION ALL SELECT 7925 AS menu_id UNION ALL SELECT 7926 AS menu_id UNION ALL SELECT 7927 AS menu_id UNION ALL SELECT 7928 AS menu_id
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id);

-- ============ 3) 后置校验（只读） ============
SELECT menu_id, menu_name, parent_id, path, component, menu_type, perms, status
FROM sys_menu WHERE menu_id BETWEEN 7901 AND 7928 ORDER BY menu_id;

SELECT menu_id, COUNT(*) AS role_cnt FROM sys_role_menu
WHERE menu_id BETWEEN 7901 AND 7928 GROUP BY menu_id ORDER BY menu_id;
