-- ============================================================================
-- 20261223_customer_info_perm_governance.sql
-- BORY ERP 客户管理敏感信息权限治理（菜单更名 + 最小权限角色补齐），幂等
--
-- 一、变更范围
--   1) sys_menu 4502 更名：客户手机号明文查看 -> 客户敏感信息明文查看
--      （权限码 customer:info:unmask 不变；现覆盖联系人手机号/邮箱与地址收货电话）
--   2) 按角色补齐客户分配/明文查看权限：
--      - common       : customer:info:assign（移交接口统一收口到该权限，保留既有移交能力）
--      - salesperson  : customer:info:unmask
--      - sales_manager: customer:info:unmask + customer:info:assign
--      admin 为超级管理员（*:*:* 通配），不写 sys_role_menu。
--
-- 二、幂等策略
--   UPDATE 带 menu_name 差异条件；INSERT 按 (role_id, menu_id) NOT EXISTS 守卫。
--
-- 三、回滚（人工确认后执行，默认不执行）
--   UPDATE sys_menu SET menu_name = '客户手机号明文查看' WHERE menu_id = 4502;
--   DELETE rm FROM sys_role_menu rm JOIN sys_role r ON r.role_id = rm.role_id
--   WHERE (r.role_key = 'common' AND rm.menu_id = 2160)
--      OR (r.role_key = 'salesperson' AND rm.menu_id = 4502)
--      OR (r.role_key = 'sales_manager' AND rm.menu_id IN (2160, 4502));
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 菜单 4502 更名 ----------
UPDATE sys_menu
SET menu_name = '客户敏感信息明文查看',
    update_by = 'admin',
    update_time = NOW()
WHERE menu_id = 4502
  AND perms = 'customer:info:unmask'
  AND menu_name <> '客户敏感信息明文查看';

-- ---------- 2) 角色授权补齐 ----------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM (
    SELECT 'common' AS role_key, 'customer:info:assign' AS perm
    UNION ALL SELECT 'salesperson', 'customer:info:unmask'
    UNION ALL SELECT 'sales_manager', 'customer:info:unmask'
    UNION ALL SELECT 'sales_manager', 'customer:info:assign'
) t
JOIN sys_role r ON r.role_key = t.role_key AND r.del_flag = '0'
JOIN sys_menu m ON m.perms = t.perm AND m.menu_type = 'F' AND m.status = '0'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu x
    WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
);

-- ---------- 3) 后置校验（只读） ----------
SELECT menu_id, menu_name, parent_id, perms, menu_type, status
FROM sys_menu
WHERE menu_id = 4502;

SELECT r.role_id, r.role_key, m.menu_id, m.perms
FROM sys_role_menu rm
JOIN sys_role r ON r.role_id = rm.role_id
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.perms IN ('customer:info:unmask', 'customer:info:assign')
ORDER BY r.role_id, m.menu_id;
