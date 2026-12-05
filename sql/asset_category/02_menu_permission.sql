-- =====================================================================
-- 固定资产分类字典 V1.0 —— 菜单与权限
-- 适用：RuoYi sys_menu（MySQL 8+）
-- 菜单：资产管理（已存在）→ 基础设置 → 资产分类
-- 幂等：全部使用 WHERE NOT EXISTS 守卫，可重复执行
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 目录：基础设置
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '基础设置', p.menu_id, 0, 'settings', NULL, 1, 0, 'M',
       '0', '0', '', 'tree', 'admin', SYSDATE(), '资产管理-基础档案配置'
FROM sys_menu p
WHERE p.menu_type = 'M' AND p.path = 'asset' AND p.parent_id = 0
  AND NOT EXISTS (SELECT 1
                  FROM sys_menu d
                  WHERE d.menu_type = 'M' AND d.path = 'settings' AND d.parent_id = p.menu_id);

-- ---------------------------------------------------------------------
-- 2. 菜单：资产分类
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '资产分类', d.menu_id, 1, 'category', 'asset/category/index', 1, 0, 'C',
       '0', '0', 'asset:category:list', 'list', 'admin', SYSDATE(), '固定资产分类字典与分类默认折旧规则'
FROM sys_menu d
WHERE d.menu_type = 'M' AND d.path = 'settings'
  AND EXISTS (SELECT 1 FROM sys_menu p
              WHERE p.menu_id = d.parent_id AND p.menu_type = 'M'
                AND p.path = 'asset' AND p.parent_id = 0)
  AND NOT EXISTS (SELECT 1
                  FROM sys_menu c
                  WHERE c.menu_type = 'C' AND c.path = 'category' AND c.parent_id = d.menu_id);

-- ---------------------------------------------------------------------
-- 3. 按钮权限
-- ---------------------------------------------------------------------
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '分类查询', m.menu_id, 1, '', '', 1, 0, 'F', '0', '0', 'asset:category:query', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'category'
  AND EXISTS (SELECT 1 FROM sys_menu d
              WHERE d.menu_id = m.parent_id AND d.menu_type = 'M' AND d.path = 'settings')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'asset:category:query');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '分类新增', m.menu_id, 2, '', '', 1, 0, 'F', '0', '0', 'asset:category:add', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'category'
  AND EXISTS (SELECT 1 FROM sys_menu d
              WHERE d.menu_id = m.parent_id AND d.menu_type = 'M' AND d.path = 'settings')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'asset:category:add');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '分类修改', m.menu_id, 3, '', '', 1, 0, 'F', '0', '0', 'asset:category:edit', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'category'
  AND EXISTS (SELECT 1 FROM sys_menu d
              WHERE d.menu_id = m.parent_id AND d.menu_type = 'M' AND d.path = 'settings')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'asset:category:edit');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '分类删除', m.menu_id, 4, '', '', 1, 0, 'F', '0', '0', 'asset:category:remove', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'category'
  AND EXISTS (SELECT 1 FROM sys_menu d
              WHERE d.menu_id = m.parent_id AND d.menu_type = 'M' AND d.path = 'settings')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'asset:category:remove');

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type,
                      visible, status, perms, icon, create_by, create_time, remark)
SELECT '折旧默认规则', m.menu_id, 5, '', '', 1, 0, 'F', '0', '0', 'asset:category:depreciation', '#', 'admin', SYSDATE(), NULL
FROM sys_menu m
WHERE m.menu_type = 'C' AND m.path = 'category'
  AND EXISTS (SELECT 1 FROM sys_menu d
              WHERE d.menu_id = m.parent_id AND d.menu_type = 'M' AND d.path = 'settings')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_type = 'F' AND perms = 'asset:category:depreciation');

-- ---------------------------------------------------------------------
-- 4. 字典：折旧起算规则
--    第一版仅供资产档案与分类默认折旧规则选择，不参与自动折旧计算。
--    会计政策确认前只允许维护默认值，不得自行推算起算月份。
-- ---------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产折旧起算规则', 'erp_asset_depreciation_start_rule', '0', 'admin', SYSDATE(),
       '固定资产折旧开始月份规则'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_depreciation_start_rule');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class,
                           is_default, status, create_by, create_time, remark)
SELECT 1, '次月起算', 'NEXT_MONTH', 'erp_asset_depreciation_start_rule', NULL, 'primary',
       'Y', '0', 'admin', SYSDATE(), '达到折旧条件的次月开始计提'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data
                  WHERE dict_type = 'erp_asset_depreciation_start_rule' AND dict_value = 'NEXT_MONTH');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class,
                           is_default, status, create_by, create_time, remark)
SELECT 2, '当月起算', 'CURRENT_MONTH', 'erp_asset_depreciation_start_rule', NULL, 'info',
       'N', '0', 'admin', SYSDATE(), '达到折旧条件的当月开始计提'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data
                  WHERE dict_type = 'erp_asset_depreciation_start_rule' AND dict_value = 'CURRENT_MONTH');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class,
                           is_default, status, create_by, create_time, remark)
SELECT 3, '人工指定', 'MANUAL', 'erp_asset_depreciation_start_rule', NULL, 'warning',
       'N', '0', 'admin', SYSDATE(), '按资产档案填写的折旧开始日期起算，必须填写开始日期'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data
                  WHERE dict_type = 'erp_asset_depreciation_start_rule' AND dict_value = 'MANUAL');

-- =====================================================================
-- 授权提示（按需手工执行）：
--   超级管理员（admin / *:*:*）无需授权；
--   其他角色需要在「角色管理 → 菜单权限」勾选：资产管理 → 基础设置 → 资产分类。
-- =====================================================================
