-- 20261220_gad_supplier_menu.sql
-- GAD 行政管理 - 独立供应商管理菜单与权限（挂在「基础管理」7716 下，占用 order 2 空位）：
--   7820 供应商管理（gad/supplier/index，权限 gad:base:supplier:list）
--   7821..7835 主档查询/新增/编辑/删除/状态，联系人查询/新增/编辑/删除/明文查看，
--              银行账户查询/新增/编辑/删除/设默认
-- 幂等：按 menu_id 判存在；角色授权按 (role_id, menu_id) 判存在。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7820 AND 7835;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7820 AND 7835;
SET NAMES utf8mb4;

-- ============ 1) 菜单与按钮 ============
INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7820, '供应商管理', 7716, 2, 'supplier', 'gad/supplier/index', NULL, 1,
       0, 'C', '0', '0', 'gad:base:supplier:list', '#', 'admin', NOW(), '', NULL, 'GAD 行政管理独立供应商主档（不复用 ERP 供应商）'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7820);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7821, '供应商查询', 7820, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:query', '#', 'admin', NOW(), '', NULL, '供应商详情查询'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7821);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7822, '供应商新增', 7820, 2, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:add', '#', 'admin', NOW(), '', NULL, '供应商主档新增'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7822);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7823, '供应商修改', 7820, 3, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:edit', '#', 'admin', NOW(), '', NULL, '供应商主档修改'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7823);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7824, '供应商删除', 7820, 4, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:remove', '#', 'admin', NOW(), '', NULL, '供应商主档逻辑删除'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7824);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7825, '供应商启停', 7820, 5, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:status', '#', 'admin', NOW(), '', NULL, '供应商启用/停用'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7825);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7826, '供应商联系人查询', 7820, 6, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:contact:list', '#', 'admin', NOW(), '', NULL, '供应商联系人查询'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7826);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7827, '供应商联系人新增', 7820, 7, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:contact:add', '#', 'admin', NOW(), '', NULL, '供应商联系人新增'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7827);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7828, '供应商联系人修改', 7820, 8, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:contact:edit', '#', 'admin', NOW(), '', NULL, '供应商联系人修改'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7828);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7829, '供应商联系人删除', 7820, 9, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:contact:remove', '#', 'admin', NOW(), '', NULL, '供应商联系人逻辑删除'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7829);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7830, '供应商联系人明文查看', 7820, 10, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:contact:unmask', '#', 'admin', NOW(), '', NULL, '查看联系人手机/邮箱明文（每次访问落敏感读审计）'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7830);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7831, '供应商银行账户查询', 7820, 11, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:bank:list', '#', 'admin', NOW(), '', NULL, '供应商银行账户查询（仅末四位）'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7831);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7832, '供应商银行账户新增', 7820, 12, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:bank:add', '#', 'admin', NOW(), '', NULL, '供应商银行账户新增'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7832);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7833, '供应商银行账户修改', 7820, 13, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:bank:edit', '#', 'admin', NOW(), '', NULL, '供应商银行账户修改'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7833);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7834, '供应商银行账户删除', 7820, 14, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:bank:remove', '#', 'admin', NOW(), '', NULL, '供应商银行账户逻辑删除'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7834);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7835, '供应商银行账户设默认', 7820, 15, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'gad:base:supplier:bank:default', '#', 'admin', NOW(), '', NULL, '供应商默认结算账户设置'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7835);

-- ============ 2) 角色授权（已拥有服务商管理 4662 或物品供应商关联 4703 的角色 + 管理员角色1） ============
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN (
    SELECT 7820 AS menu_id
    UNION ALL SELECT 7821
    UNION ALL SELECT 7822
    UNION ALL SELECT 7823
    UNION ALL SELECT 7824
    UNION ALL SELECT 7825
    UNION ALL SELECT 7826
    UNION ALL SELECT 7827
    UNION ALL SELECT 7828
    UNION ALL SELECT 7829
    UNION ALL SELECT 7830
    UNION ALL SELECT 7831
    UNION ALL SELECT 7832
    UNION ALL SELECT 7833
    UNION ALL SELECT 7834
    UNION ALL SELECT 7835
) n
WHERE rm.menu_id IN (4662, 4703)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id FROM (
    SELECT 7820 AS menu_id
    UNION ALL SELECT 7821
    UNION ALL SELECT 7822
    UNION ALL SELECT 7823
    UNION ALL SELECT 7824
    UNION ALL SELECT 7825
    UNION ALL SELECT 7826
    UNION ALL SELECT 7827
    UNION ALL SELECT 7828
    UNION ALL SELECT 7829
    UNION ALL SELECT 7830
    UNION ALL SELECT 7831
    UNION ALL SELECT 7832
    UNION ALL SELECT 7833
    UNION ALL SELECT 7834
    UNION ALL SELECT 7835
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id);

-- ============ 3) 后置校验（只读） ============
SELECT menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, status
FROM sys_menu
WHERE menu_id BETWEEN 7820 AND 7835
ORDER BY menu_id;

SELECT menu_id, COUNT(*) AS role_cnt
FROM sys_role_menu
WHERE menu_id BETWEEN 7820 AND 7835
GROUP BY menu_id
ORDER BY menu_id;
