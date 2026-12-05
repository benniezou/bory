-- =====================================================================
-- 统一业务编码引擎 V1.0 —— 菜单与权限
-- 适用：RuoYi sys_menu（MySQL 8+）
-- 幂等：全部使用 WHERE NOT EXISTS 守卫，可重复执行
-- 说明：菜单挂在「系统管理」（parent_id = 1）下；
--       菜单 id 交由 auto_increment 生成，避免与目标环境既有号段冲突。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 目录：编码规则管理（列表 + 设计器入口）
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '编码规则管理', 1, 10, 'number-rule', 'system/number/rule/index', 1, 0, 'C',
       '0', '0', 'system:number:list', 'tree-table', 'admin', SYSDATE(), '统一业务编码引擎-规则列表与设计器'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'C' AND path = 'number-rule' AND parent_id = 1);

-- 规则管理按钮
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '规则查询', m.menu_id, 1, '', '', 1, 0, 'F', '0', '0', 'system:number:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'number-rule' AND m.parent_id = 1
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'system:number:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '规则新增', m.menu_id, 2, '', '', 1, 0, 'F', '0', '0', 'system:number:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'number-rule' AND m.parent_id = 1
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'system:number:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '规则修改', m.menu_id, 3, '', '', 1, 0, 'F', '0', '0', 'system:number:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'number-rule' AND m.parent_id = 1
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'system:number:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '规则删除', m.menu_id, 4, '', '', 1, 0, 'F', '0', '0', 'system:number:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'number-rule' AND m.parent_id = 1
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'system:number:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '规则发布/停用', m.menu_id, 5, '', '', 1, 0, 'F', '0', '0', 'system:number:publish', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'number-rule' AND m.parent_id = 1
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'system:number:publish');

-- ---------------------------------------------------------------------
-- 2. 目录：编码生成日志
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '编码生成日志', 1, 11, 'number-log', 'system/number/log/index', 1, 0, 'C',
       '0', '0', 'system:numberlog:list', 'log', 'admin', SYSDATE(), '统一业务编码引擎-生成日志'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'C' AND path = 'number-log' AND parent_id = 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '日志查询', m.menu_id, 1, '', '', 1, 0, 'F', '0', '0', 'system:numberlog:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'number-log' AND m.parent_id = 1
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'system:numberlog:query');

-- ---------------------------------------------------------------------
-- 3. 目录：编码字段目录（只读）
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '编码字段目录', 1, 12, 'number-field', 'system/number/field/index', 1, 0, 'C',
       '0', '0', 'system:number:field', 'list', 'admin', SYSDATE(), '统一业务编码引擎-业务字段目录（只读）'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'C' AND path = 'number-field' AND parent_id = 1);

-- =====================================================================
-- 授权提示（按需手工执行）：
-- 非管理员角色需要显式授权后才能看到菜单：
--   INSERT INTO sys_role_menu (role_id, menu_id)
--   SELECT 2, menu_id FROM sys_menu
--   WHERE perms LIKE 'system:number%' AND menu_id NOT IN (SELECT menu_id FROM sys_role_menu WHERE role_id = 2);
-- =====================================================================
