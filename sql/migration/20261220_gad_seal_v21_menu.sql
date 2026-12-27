-- 20261220_gad_seal_v21_menu.sql
-- ADM-09 V2.1 印章管理菜单/权限增量：
--   * 新增报表页：印章统计（SEAL-01..07，gad/affair/seal-report/index，权限 gad:affair:seal:report）；
--   * 用印申请新增业务动作权限：登记申请/开始用印/完成用印/实际用印记录；
--   * 旧审批权限（submit/review/confirm/use）保留不删，避免影响历史角色配置，但后端不再使用。
-- 幂等：按 menu_id 判存在；角色授权按 (role_id, menu_id) 判存在。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id IN (7810,7811,7812,7813,7814);
--   DELETE FROM sys_menu WHERE menu_id IN (7810,7811,7812,7813,7814);
SET NAMES utf8mb4;

-- ============ 1) 菜单与按钮 ============
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7810, '印章统计', 7723, 8, 'seal-report', 'gad/affair/seal-report/index', NULL, 1,
       0, 'C', '0', '0', 'gad:affair:seal:report', '#', 'admin', NOW(), '', NULL, 'ADM-09 V2.1 印章及合同统计（SEAL-01..07）'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7810);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7811, '用印申请登记', 5276, 9, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:affair:sealapp:register', '#', 'admin', NOW(), '', NULL, 'V2.1：DRAFT→PENDING_USE 登记申请'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7811);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7812, '用印申请开始用印', 5276, 10, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:affair:sealapp:start', '#', 'admin', NOW(), '', NULL, 'V2.1：PENDING_USE→IN_USE 开始用印'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7812);

INSERT INTO sys_menu
(menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7813, '用印申请完成用印', 5276, 11, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:affair:sealapp:complete', '#', 'admin', NOW(), '', NULL, 'V2.1：IN_USE→COMPLETED 完成用印'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7813);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7814, '实际用印记录', 5276, 12, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:affair:sealapp:usage', '#', 'admin', NOW(), '', NULL, 'V2.1：实际用印记录查询与维护'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7814);

-- 可选：旧菜单名称对齐 V2.1 语义（不删除旧权限行，避免既有角色授权失效）
UPDATE sys_menu SET menu_name = '用印申请提交（旧）', status = '1' WHERE menu_id = 5280 AND menu_name = '用印申请提交';
UPDATE sys_menu SET menu_name = '用印申请审核（旧）', status = '1' WHERE menu_id = 5281 AND menu_name = '用印申请审核';
UPDATE sys_menu SET menu_name = '用印申请确认（旧）', status = '1' WHERE menu_id = 5283 AND menu_name = '用印申请确认';
UPDATE sys_menu SET menu_name = '用印申请实际用印（旧）', status = '1' WHERE menu_id = 5284 AND menu_name = '用印申请实际用印';

-- ============ 2) 角色授权（沿用已有页面/列表权限的角色 + 管理员角色1） ============
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, 7810
FROM sys_role_menu rm
WHERE rm.menu_id = 5271
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = 7810);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 7810 FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 7810);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN (
    SELECT 7811 AS menu_id
    UNION ALL SELECT 7812
    UNION ALL SELECT 7813
    UNION ALL SELECT 7814
) n
WHERE rm.menu_id = 5276
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id FROM (
    SELECT 7811 AS menu_id
    UNION ALL SELECT 7812
    UNION ALL SELECT 7813
    UNION ALL SELECT 7814
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id);

-- ============ 3) 后置校验（只读） ============
SELECT menu_id, menu_name, parent_id, path, component, menu_type, perms, status
FROM sys_menu
WHERE menu_id IN (7810, 7811, 7812, 7813, 7814)
ORDER BY menu_id;

SELECT menu_id, COUNT(*) AS role_cnt
FROM sys_role_menu
WHERE menu_id IN (7810, 7811, 7812, 7813, 7814)
GROUP BY menu_id
ORDER BY menu_id;
