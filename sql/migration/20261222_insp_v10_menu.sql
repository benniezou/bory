-- 20261222_insp_v10_menu.sql
-- 巡检功能重构 V1.0 菜单与权限调整：
--   * 7901「巡检基础库」更名为「巡检标准」；7905 按钮更名为「巡检标准编辑」；
--     菜单 path/component 保持不变（gad/insp/library/index），页面内容已重构为巡检标准列表与编辑。
--   * 新增 7931「巡检记录」页面（gad/insp/record/index，权限 gad:insp:record:list）与
--     7932「巡检记录查询」按钮（权限 gad:insp:record:query），父级 4653，排在巡检任务之后。
--   * 7904「巡检整改」首期不启用，visible 置 '1' 隐藏（不删除菜单与授权，二期可恢复）。
--   * 新增菜单沿用拥有 7903（巡检任务）的角色授权 + 管理员角色 1。
-- 幂等：UPDATE 幂等；INSERT 按 menu_id / (role_id, menu_id) NOT EXISTS 守卫。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id IN (7931, 7932);
--   DELETE FROM sys_menu WHERE menu_id IN (7931, 7932);
--   UPDATE sys_menu SET menu_name = '巡检基础库', visible = '0' WHERE menu_id = 7904;
--   UPDATE sys_menu SET menu_name = '巡检基础库编辑' WHERE menu_id = 7905;
--   UPDATE sys_menu SET menu_name = '巡检基础库' WHERE menu_id = 7901;
SET NAMES utf8mb4;

-- ============ 1) 既有菜单调整 ============
UPDATE sys_menu SET menu_name = '巡检标准', remark = '巡检标准（原巡检基础库）：标准基础信息与项次维护'
WHERE menu_id = 7901;

UPDATE sys_menu SET menu_name = '巡检标准编辑'
WHERE menu_id = 7905;

UPDATE sys_menu SET visible = '1', remark = '统一巡检/保养异常整改（V1.0 首期隐藏，二期启用）'
WHERE menu_id = 7904;

-- ============ 2) 新增巡检记录菜单与按钮 ============
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7931, '巡检记录', 4653, 44, 'inspection-record', 'gad/insp/record/index', NULL, 1,
       0, 'C', '0', '0', 'gad:insp:record:list', '#', 'admin', NOW(), '', NULL, '巡检记录（已完成巡检任务只读档案）'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7931);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7932, '巡检记录查询', 7931, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:insp:record:query', '#', 'admin', NOW(), '', NULL, '巡检记录只读详情查询'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7932);

-- ============ 3) 角色授权（沿用拥有巡检任务菜单 7903 的角色 + 管理员角色 1） ============
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN (
    SELECT 7931 AS menu_id
    UNION ALL SELECT 7932 AS menu_id
) n
WHERE rm.menu_id = 7903
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id
FROM (
    SELECT 7931 AS menu_id UNION ALL SELECT 7932 AS menu_id
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id);

-- ============ 4) 后置校验（只读） ============
SELECT menu_id, menu_name, parent_id, path, component, menu_type, visible, status, perms
FROM sys_menu WHERE menu_id IN (7901, 7904, 7905, 7931, 7932) ORDER BY menu_id;

SELECT menu_id, COUNT(*) AS role_cnt FROM sys_role_menu
WHERE menu_id IN (7931, 7932) GROUP BY menu_id ORDER BY menu_id;
