-- 设备管理 V1.1 · 第五阶段 · 10 IT 专业设备菜单
--
-- 挂载点：3410「资产管理」→ 新增目录「IT设备」→ 电脑终端 / 便携设备 / 服务器及虚拟机。
-- 前端页面：bory-ui/src/views/asset/it/{computer,portable,server}/index.vue（与 HEAD 74dde7a 一致）。
-- 权限口径：列表读 asset:it:list；引入 asset:it:import；档案保存 asset:it:edit
--   （后端 AssetItArchiveController / AssetItExtensionController 现网注解一致）。
--
-- 不写角色授权：菜单可见性由 rbca 授权决定，属 00_README 已知遗留 #17（开放裁定），
--   本脚本只建菜单与按钮载体，admin 天然全量可见，其余角色由用户裁定后再授。
-- 幂等：目录按 (parent_id,path,menu_type) 判重；页面按 component 判重；按钮按 (parent_id,perms) 判重。
--
-- 执行：docker exec -i -e MYSQL_PWD=$P mysql mysql -uroot aerps < sql/equipment_v11/10_it_menus.sql

SET NAMES utf8mb4;

-- 1) 目录：IT设备（3410 下 order 8，紧随报废记录 7 之后）
INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 'IT设备', 3410, 8, 'it', NULL, '', '', 1, 0, 'M', '0', '0', '', 'server', 'admin', NOW(),
       'IT 专业设备（电脑终端/便携/服务器及虚拟机）'
  FROM DUAL
 WHERE EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 3410)
   AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE parent_id = 3410 AND path = 'it' AND menu_type = 'M');

-- 2) 电脑终端
INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '电脑终端', t.mid, 1, 'computer', 'asset/it/computer/index', '', '', 1, 0, 'C', '0', '0',
       'asset:it:list', 'monitor', 'admin', NOW(), 'IT 电脑终端专业档案'
  FROM (SELECT menu_id AS mid FROM sys_menu WHERE parent_id = 3410 AND path = 'it' AND menu_type = 'M' LIMIT 1) t
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE component = 'asset/it/computer/index');

-- 3) 便携设备
INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '便携设备', t.mid, 2, 'portable', 'asset/it/portable/index', '', '', 1, 0, 'C', '0', '0',
       'asset:it:list', 'phone', 'admin', NOW(), 'IT 便携设备专业档案'
  FROM (SELECT menu_id AS mid FROM sys_menu WHERE parent_id = 3410 AND path = 'it' AND menu_type = 'M' LIMIT 1) t
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE component = 'asset/it/portable/index');

-- 4) 服务器及虚拟机
INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT '服务器及虚拟机', t.mid, 3, 'server', 'asset/it/server/index', '', '', 1, 0, 'C', '0', '0',
       'asset:it:list', 'server', 'admin', NOW(), 'IT 服务器及虚拟机专业档案（asset_server_info 合并口径）'
  FROM (SELECT menu_id AS mid FROM sys_menu WHERE parent_id = 3410 AND path = 'it' AND menu_type = 'M' LIMIT 1) t
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE component = 'asset/it/server/index');

-- 5) 按钮：引入（asset:it:import）与编辑档案（asset:it:edit），按页面挂载
INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT x.name, c.menu_id, x.ord, '', NULL, '', '', 1, 0, 'F', '0', '0', x.perm, '#', 'admin', NOW(), x.remark
  FROM (SELECT menu_id FROM sys_menu WHERE component = 'asset/it/computer/index' LIMIT 1) c
  JOIN (SELECT '引入电脑' AS name, 1 AS ord, 'asset:it:import' AS perm, '从资产台账引入电脑专业档案' AS remark
        UNION ALL
        SELECT '编辑档案', 2, 'asset:it:edit', '电脑专业档案编辑') x
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.parent_id = c.menu_id AND m.perms = x.perm);

INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT x.name, c.menu_id, x.ord, '', NULL, '', '', 1, 0, 'F', '0', '0', x.perm, '#', 'admin', NOW(), x.remark
  FROM (SELECT menu_id FROM sys_menu WHERE component = 'asset/it/portable/index' LIMIT 1) c
  JOIN (SELECT '引入便携设备' AS name, 1 AS ord, 'asset:it:import' AS perm, '从资产台账引入便携设备档案' AS remark
        UNION ALL
        SELECT '编辑档案', 2, 'asset:it:edit', '便携设备档案编辑') x
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.parent_id = c.menu_id AND m.perms = x.perm);

INSERT INTO sys_menu
    (menu_name, parent_id, order_num, path, component, query, route_name, is_frame, is_cache,
     menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT x.name, c.menu_id, x.ord, '', NULL, '', '', 1, 0, 'F', '0', '0', x.perm, '#', 'admin', NOW(), x.remark
  FROM (SELECT menu_id FROM sys_menu WHERE component = 'asset/it/server/index' LIMIT 1) c
  JOIN (SELECT '引入服务器' AS name, 1 AS ord, 'asset:it:import' AS perm, '从资产台账引入服务器专业档案' AS remark
        UNION ALL
        SELECT '编辑档案', 2, 'asset:it:edit', '服务器专业档案编辑') x
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.parent_id = c.menu_id AND m.perms = x.perm);

-- 6) 落库自证：目录 1 + 页面 3 + 按钮 6
SELECT '10 IT 菜单' AS `检查项`,
       CONCAT('目录=', d.n, '/1  页面=', p.n, '/3  按钮=', b.n, '/6') AS `实际`,
       IF(d.n = 1 AND p.n = 3 AND b.n = 6, 'PASS', 'FAIL') AS `结论`
  FROM (SELECT COUNT(*) AS n FROM sys_menu WHERE parent_id = 3410 AND path = 'it' AND menu_type = 'M') d,
       (SELECT COUNT(*) AS n FROM sys_menu WHERE component IN
               ('asset/it/computer/index','asset/it/portable/index','asset/it/server/index')) p,
       (SELECT COUNT(*) AS n FROM sys_menu
         WHERE menu_type = 'F' AND perms IN ('asset:it:import','asset:it:edit')
           AND parent_id IN (SELECT menu_id FROM sys_menu WHERE component IN
               ('asset/it/computer/index','asset/it/portable/index','asset/it/server/index'))) b;
