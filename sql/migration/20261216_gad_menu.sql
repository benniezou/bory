-- 20261216_gad_menu.sql
-- GAD 行政管理菜单与权限种子（1 顶层目录 + 4 一级菜单 + 27 按钮 = 32 条权限行）
-- 控制器来源：bory-admin/src/main/java/com/bory/web/controller/gad/*
--   * /gad/base/place            gad:base:place:{list,query,add,edit,disable,close}
--   * /gad/base/provider         gad:base:provider:{list,query,add,edit,disable,close}
--   * /gad/base/provider-category gad:base:provider-category:{query,add,edit,enable,disable,delete,group}
--   * /gad/vehicle/category      gad:vehicle:category:{list,query,add,edit,remove}
--   * /gad/vehicle/car           gad:vehicle:car:{list,query,add,edit,remove,scrap,lock}
-- 页面来源：bory-ui/src/views/gad/{office-location,vendor,vehicle/category,vehicle/car}/index.vue
--   * office-site 为旧兼容视图，与 office-location 共用同一组 /gad/base/place 权限，不重复挂菜单
-- 约定：
--   * 菜单 ID 全部自增，不写死 GAD-Q25 待分配的 3400/3401-3411/3501-35xx 区间
--   * 每条 INSERT 以 perms 为键 NOT EXISTS 守卫，可重复执行
--   * admin 授权使用 INSERT IGNORE，依赖 sys_role_menu(role_id, menu_id) 复合主键
-- 回滚（人工确认后执行，默认注释）：
--   DELETE rm FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id = rm.menu_id
--     WHERE m.perms = 'gad' OR m.perms LIKE 'gad:%';
--   DELETE FROM sys_menu WHERE perms LIKE 'gad:%';
--   DELETE FROM sys_menu WHERE perms = 'gad';
SET NAMES utf8mb4;

-- =====================================================================
-- 段 1：顶层目录「行政管理」
-- =====================================================================
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '行政管理', 0, 18, 'gad', NULL, 1, 0, 'M', '0', '0', 'gad', 'build', 'admin', NOW(), 'GAD行政管理目录'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'gad');
SET @gad_dir := (SELECT menu_id FROM sys_menu WHERE perms = 'gad' LIMIT 1);

-- =====================================================================
-- 段 2：一级菜单 + 按钮
-- =====================================================================

-- 2.1 办公场所（/gad/base/place，6 串 = list + query/add/edit/disable/close）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '办公场所', @gad_dir, 1, 'office-location', 'gad/office-location/index', 1, 0,
       'C', '0', '0', 'gad:base:place:list', 'tree', 'admin', NOW(), 'GAD办公场所档案'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'gad:base:place:list');
SET @place_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'gad:base:place:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('场所', v.act_name), @place_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'gad:base:place:query' AS perm
    UNION ALL SELECT '新增', 2, 'gad:base:place:add'
    UNION ALL SELECT '修改', 3, 'gad:base:place:edit'
    UNION ALL SELECT '暂停', 4, 'gad:base:place:disable'
    UNION ALL SELECT '关闭', 5, 'gad:base:place:close'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.2 服务商管理（/gad/base/provider 6 串 + /gad/base/provider-category 7 串）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '服务商管理', @gad_dir, 2, 'vendor', 'gad/vendor/index', 1, 0,
       'C', '0', '0', 'gad:base:provider:list', 'peoples', 'admin', NOW(), 'GAD行政服务商档案'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'gad:base:provider:list');
SET @vendor_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'gad:base:provider:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('服务商', v.act_name), @vendor_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'gad:base:provider:query' AS perm
    UNION ALL SELECT '新增', 2, 'gad:base:provider:add'
    UNION ALL SELECT '修改', 3, 'gad:base:provider:edit'
    UNION ALL SELECT '暂停', 4, 'gad:base:provider:disable'
    UNION ALL SELECT '关闭', 5, 'gad:base:provider:close'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('服务商分类', v.act_name), @vendor_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 6 AS ord, 'gad:base:provider-category:query' AS perm
    UNION ALL SELECT '新增', 7, 'gad:base:provider-category:add'
    UNION ALL SELECT '修改', 8, 'gad:base:provider-category:edit'
    UNION ALL SELECT '启用', 9, 'gad:base:provider-category:enable'
    UNION ALL SELECT '停用', 10, 'gad:base:provider-category:disable'
    UNION ALL SELECT '删除', 11, 'gad:base:provider-category:delete'
    UNION ALL SELECT '集团管理', 12, 'gad:base:provider-category:group'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.3 车辆分类（/gad/vehicle/category，5 串 = list + query/add/edit/remove）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '车辆分类', @gad_dir, 3, 'vehicle-category', 'gad/vehicle/category/index', 1, 0,
       'C', '0', '0', 'gad:vehicle:category:list', 'list', 'admin', NOW(), 'GAD车辆分类'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'gad:vehicle:category:list');
SET @vcat_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'gad:vehicle:category:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('车辆分类', v.act_name), @vcat_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'gad:vehicle:category:query' AS perm
    UNION ALL SELECT '新增', 2, 'gad:vehicle:category:add'
    UNION ALL SELECT '修改', 3, 'gad:vehicle:category:edit'
    UNION ALL SELECT '删除', 4, 'gad:vehicle:category:remove'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- 2.4 车辆档案（/gad/vehicle/car，7 串 = list + query/add/edit/remove/scrap/lock）
INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '车辆档案', @gad_dir, 4, 'vehicle-car', 'gad/vehicle/car/index', 1, 0,
       'C', '0', '0', 'gad:vehicle:car:list', 'table', 'admin', NOW(), 'GAD车辆档案'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'gad:vehicle:car:list');
SET @vcar_menu := (SELECT menu_id FROM sys_menu WHERE perms = 'gad:vehicle:car:list' LIMIT 1);

INSERT INTO sys_menu (menu_name, parent_id, order_num, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT CONCAT('车辆', v.act_name), @vcar_menu, v.ord, '', NULL, 1, 0, 'F', '0', '0', v.perm, '#', 'admin', NOW(), ''
FROM (
    SELECT '查询' AS act_name, 1 AS ord, 'gad:vehicle:car:query' AS perm
    UNION ALL SELECT '新增', 2, 'gad:vehicle:car:add'
    UNION ALL SELECT '修改', 3, 'gad:vehicle:car:edit'
    UNION ALL SELECT '删除', 4, 'gad:vehicle:car:remove'
    UNION ALL SELECT '报废', 5, 'gad:vehicle:car:scrap'
    UNION ALL SELECT '锁定', 6, 'gad:vehicle:car:lock'
) v
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perm);

-- =====================================================================
-- 段 3：admin 全量授权（目录 + 4 菜单 + 27 按钮；INSERT IGNORE 幂等）
-- =====================================================================
INSERT IGNORE INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE r.role_key = 'admin' AND (m.perms = 'gad' OR m.perms LIKE 'gad:%');
