-- 20261221_hrm_employee_restructure_role_grant.sql
-- HRM 员工照片接入统一文件后：为持有员工主档/扩展资料权限的角色补齐文件权限（幂等）
--   菜单 7950-7955 = common:file:query / upload / bind / unbind / download / preview；
--   管理端权限（7956 admin / 7957 cleanup / 7958 restore）不随业务角色授予。
-- 匹配菜单权限：hrm:employee:list/query/add/edit/remove（4588-4592）与
--              hrm:employee-extension:query/edit（4650/4651）。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7950 AND 7955
--     AND role_id IN (SELECT DISTINCT rm.role_id FROM (SELECT role_id, menu_id FROM sys_role_menu) rm WHERE rm.menu_id IN (4588,4589,4590,4591,4592,4650,4651));
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
JOIN (
    SELECT 7950 AS menu_id
    UNION ALL SELECT 7951
    UNION ALL SELECT 7952
    UNION ALL SELECT 7953
    UNION ALL SELECT 7954
    UNION ALL SELECT 7955
) n
WHERE m.perms IN (
        'hrm:employee:list', 'hrm:employee:query', 'hrm:employee:add',
        'hrm:employee:edit', 'hrm:employee:remove',
        'hrm:employee-extension:query', 'hrm:employee-extension:edit'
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
WHERE rm.menu_id BETWEEN 7950 AND 7955
ORDER BY rm.role_id, rm.menu_id;
