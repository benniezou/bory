-- 20261220_unified_file_menu.sql
-- 系统管理 → 文件管理 菜单与权限按钮（挂在「系统管理」menu_id=1 下，order 13）：
--   7950 文件管理（system/file/index，权限 common:file:query）
--   7951 文件上传 common:file:upload
--   7952 文件绑定 common:file:bind
--   7953 文件解绑 common:file:unbind
--   7954 文件下载 common:file:download
--   7955 文件预览 common:file:preview
--   7956 文件管理 common:file:admin
--   7957 文件清理 common:file:cleanup
--   7958 文件恢复 common:file:restore
-- 幂等：按 menu_id 判存在；角色授权按 (role_id, menu_id) 判存在。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7950 AND 7958;
--   DELETE FROM sys_menu WHERE menu_id BETWEEN 7950 AND 7958;
SET NAMES utf8mb4;

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7950, '文件管理', 1, 13, 'file', 'system/file/index', NULL, 1,
       0, 'C', '0', '0', 'common:file:query', 'upload', 'admin', NOW(), '', NULL, 'BORY 统一文件管理'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7950);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7951, '文件上传', 7950, 1, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:upload', '#', 'admin', NOW(), '', NULL, '上传文件'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7951);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7952, '文件绑定', 7950, 2, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:bind', '#', 'admin', NOW(), '', NULL, '文件绑定业务'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7952);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7953, '文件解绑', 7950, 3, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:unbind', '#', 'admin', NOW(), '', NULL, '文件解绑业务'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7953);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7954, '文件下载', 7950, 4, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:download', '#', 'admin', NOW(), '', NULL, '文件下载'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7954);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7955, '文件预览', 7950, 5, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:preview', '#', 'admin', NOW(), '', NULL, '文件预览'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7955);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7956, '文件管理', 7950, 6, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:admin', '#', 'admin', NOW(), '', NULL, '文件管理后台操作'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7956);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7957, '文件清理', 7950, 7, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:cleanup', '#', 'admin', NOW(), '', NULL, '物理文件清理与过期清理'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7957);

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7958, '文件恢复', 7950, 8, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:restore', '#', 'admin', NOW(), '', NULL, '隔离文件恢复'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7958);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id
FROM (
    SELECT 7950 AS menu_id
    UNION ALL SELECT 7951
    UNION ALL SELECT 7952
    UNION ALL SELECT 7953
    UNION ALL SELECT 7954
    UNION ALL SELECT 7955
    UNION ALL SELECT 7956
    UNION ALL SELECT 7957
    UNION ALL SELECT 7958
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id);

-- 后置校验（只读）
SELECT menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, status
FROM sys_menu
WHERE menu_id BETWEEN 7950 AND 7958
ORDER BY menu_id;
