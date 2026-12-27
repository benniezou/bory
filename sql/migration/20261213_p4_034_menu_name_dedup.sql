-- P4-034：清理 3761「项目管理」下两组同父同名菜单（D-034：重命名 + 详情路由保持隐藏 + 保留子菜单）
--   3960「项目工作台」(C, path=detail/:id)  -> 「项目详情」，visible 保持 '1'（隐藏详情路由，仅路由可达）
--   3900「项目档案」(M, 目录)               -> 「档案管理」，子菜单 3901/3902/3903 原样保留
-- 3762「项目工作台」(C, path=workbench) 与 3763「项目档案」(C) 不改名，保持既有隐藏页路由语义。
-- 幂等：两处均以“旧名”作守卫，重复执行影响 0 行；不写 sys_role_menu（两 ID 均无授权），不影响权限串。
-- 注：sys_show_hide 字典 0=显示 1=隐藏。

UPDATE sys_menu SET menu_name = '项目详情', visible = '1', update_time = NOW()
WHERE menu_id = 3960 AND menu_name = '项目工作台';

UPDATE sys_menu SET menu_name = '档案管理', update_time = NOW()
WHERE menu_id = 3900 AND menu_name = '项目档案';

-- 校验（执行后人工核对输出）：
-- SELECT menu_id, menu_name, parent_id, menu_type, visible, path, component, perms
--   FROM sys_menu WHERE menu_id IN (3761,3762,3763,3900,3960,3901,3902,3903) ORDER BY menu_id;
-- SELECT COUNT(*) FROM sys_menu WHERE parent_id = 3761 AND menu_name IN ('项目工作台','项目档案','项目详情','档案管理');
--   期望：重命名后 3761 下四类名称各 1 条（项目工作台=3762 隐藏页、项目详情=3960 隐藏页、项目档案=3763 隐藏页、档案管理=3900 目录）。
