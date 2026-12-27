-- 20261220_unified_file_menu_role_grant.sql
-- 统一文件管理：为持有印章业务权限的角色补齐业务级文件权限（幂等）
-- 背景：印章附件接入统一文件后端后，上传/预览/下载/查询/绑定/解绑接口分别要求
--   common:file:upload / preview / download / query / bind / unbind（菜单 7950-7955）；
--   20261220_unified_file_menu.sql 仅将 7950-7958 授予超级管理员角色 1。
-- 本脚本沿用 20261220_gad_seal_v21_menu.sql 的授权模式：
--   凡持有任意印章页面/按钮权限（5271..5284、7810..7814）的角色，同步补齐 7950-7955；
--   管理端权限（7956 admin / 7957 cleanup / 7958 restore）不随业务角色授予。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7950 AND 7955 AND role_id <> 1;
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN (
    SELECT 7950 AS menu_id
    UNION ALL SELECT 7951
    UNION ALL SELECT 7952
    UNION ALL SELECT 7953
    UNION ALL SELECT 7954
    UNION ALL SELECT 7955
) n
WHERE rm.menu_id IN (
      5271, 5272, 5273, 5274, 5275, 5276, 5277, 5278, 5279, 5280,
      5281, 5282, 5283, 5284, 7810, 7811, 7812, 7813, 7814
    )
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.role_id = rm.role_id)
  AND EXISTS (SELECT 1 FROM sys_menu fm WHERE fm.menu_id = n.menu_id)
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = n.menu_id
  );

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, n.menu_id FROM (
    SELECT 7950 AS menu_id
    UNION ALL SELECT 7951
    UNION ALL SELECT 7952
    UNION ALL SELECT 7953
    UNION ALL SELECT 7954
    UNION ALL SELECT 7955
) n
WHERE EXISTS (SELECT 1 FROM sys_role WHERE role_id = 1)
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = 1 AND x.menu_id = n.menu_id
  );

-- 后置校验（只读）
SELECT rm.role_id, r.role_name, rm.menu_id, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE rm.menu_id BETWEEN 7950 AND 7958
ORDER BY rm.role_id, rm.menu_id;

SELECT role_id, COUNT(*) AS seal_perm_cnt
FROM sys_role_menu
WHERE menu_id IN (
      5271, 5272, 5273, 5274, 5275, 5276, 5277, 5278, 5279, 5280,
      5281, 5282, 5283, 5284, 7810, 7811, 7812, 7813, 7814
    )
GROUP BY role_id
ORDER BY role_id;
