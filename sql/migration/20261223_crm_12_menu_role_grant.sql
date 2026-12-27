-- ============================================================================
-- 20261223_crm_12_menu_role_grant.sql
-- BORY CRM 菜单角色授权（超级管理员），幂等
--
-- 一、用途
--   20261222_crm_10_menu_permissions.sql 按设计只写 sys_menu（20 条：1 根目录 + 8 页面 + 11 按钮），
--   不写 sys_role_menu。本脚本沿用既有模块菜单脚本惯例，将 CRM 菜单授予超级管理员角色
--   （role_key = 'admin'），其余角色（普通角色/开发/运维）不自动授予，按需在后台角色管理配置。
--
-- 二、幂等策略
--   按 (role_id, menu_id) NOT EXISTS 守卫，可重复执行，不产生重复行。
--
-- 三、口径依据
--   CRM 菜单 menu_id 固定段 202612221600100001 ~ 202612221600100801，
--   权限码以 'crm' 根 + 'crm:%' 模块码标识（与 10 脚本一致）。
--
-- 四、回滚（人工确认后执行，默认不执行）
--   DELETE rm FROM sys_role_menu rm
--   JOIN sys_menu m ON m.menu_id = rm.menu_id
--   WHERE m.menu_id BETWEEN 202612221600100001 AND 202612221600100801
--     AND (m.perms = 'crm' OR m.perms LIKE 'crm:%');
-- ============================================================================
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id BETWEEN 202612221600100001 AND 202612221600100801
WHERE r.role_key = 'admin'
  AND (m.perms = 'crm' OR m.perms LIKE 'crm:%')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x
      WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

-- 后置校验（只读）
SELECT 'crm_role_grant' AS chk, r.role_id, r.role_key, COUNT(*) AS cnt
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.menu_id BETWEEN 202612221600100001 AND 202612221600100801
  AND (m.perms = 'crm' OR m.perms LIKE 'crm:%')
GROUP BY r.role_id, r.role_key
ORDER BY r.role_id;

SELECT 'crm_grant_total' AS chk, COUNT(*) AS cnt
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.menu_id BETWEEN 202612221600100001 AND 202612221600100801
  AND (m.perms = 'crm' OR m.perms LIKE 'crm:%');
