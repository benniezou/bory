-- 20261221_unified_file_directory_menu.sql
-- 统一文件管理目录权限：系统管理 → 文件管理 下新增按钮「目录管理」（menu_id=7959）。
-- 权限标识：common:file:directory（目录新增/修改/移动/禁用启用/删除）。
-- 授权策略（幂等）：
--   1) 角色 1（超级管理员）兜底授予 7959；
--   2) 已持有文件上传（7951）或文件管理端（7956/7957/7958）的角色同步授予 7959，
--      使业务上传角色可维护自定义目录、管理端角色可维护标准目录；
--   3) 仅持有 common:file:query 的只读角色不自动授予目录写权限。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id = 7959;
--   DELETE FROM sys_menu WHERE menu_id = 7959;
SET NAMES utf8mb4;

INSERT INTO sys_menu
    (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame,
     is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 7959, '目录管理', 7950, 9, '', NULL, NULL, 1,
       0, 'F', '0', '0', 'common:file:directory', '#', 'admin', NOW(), '', NULL, '文件目录新增/修改/移动/禁用启用/删除'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 7959);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, 7959
FROM sys_role_menu rm
WHERE rm.menu_id IN (7951, 7956, 7957, 7958)
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.role_id = rm.role_id)
  AND EXISTS (SELECT 1 FROM sys_menu m WHERE m.menu_id = 7959)
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = 7959
  );

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 7959
FROM DUAL
WHERE EXISTS (SELECT 1 FROM sys_role r WHERE r.role_id = 1)
  AND EXISTS (SELECT 1 FROM sys_menu m WHERE m.menu_id = 7959)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = 7959);

-- 后置校验（只读）
SELECT menu_id, menu_name, parent_id, menu_type, perms, status
FROM sys_menu
WHERE menu_id = 7959;

SELECT rm.role_id, r.role_name, rm.menu_id, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE rm.menu_id = 7959
ORDER BY rm.role_id;
