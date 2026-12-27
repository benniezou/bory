-- ============================================================================
-- 20261223_sales_role_user_binding.sql
-- BORY ERP 业务员/业务主管账号角色绑定与孤儿行清理，幂等
--
-- 一、背景与范围
--   1) 业务主管：常晓峰（user_name=0606019，user_id=1170679673971531799）
--      -> sales_manager
--   2) 业务员：
--      吴忠鞠（0804027，1170679673971531810）
--      姚志强（0809024，1170679673971531815）
--      胡亚娟（2007002，1170680017803796999）
--      李琼洁（2305001，1170680064872276512）
--      -> salesperson
--   3) 清理 sys_user_role 中的孤儿行 (user_id=1, role_id=1)：
--      sys_user 不存在 user_id=1；实际超级管理员为 user_id=1170679673971531779，
--      由 Constants.ADMIN_USER_ID/用户名白名单绕过权限校验，无需角色绑定。
--   仅绑定/清理上述数据，不改动 sys_user、sys_role 定义。
--
-- 二、幂等策略
--   INSERT 按 (user_id, role_id) NOT EXISTS + 账号/角色有效性守卫；
--   DELETE 仅在 sys_user 对应行仍不存在时删除孤儿行。
--
-- 三、回滚（人工确认后执行，默认不执行）
--   DELETE ur FROM sys_user_role ur
--   WHERE ur.user_id IN (1170679673971531799,1170679673971531810,
--                        1170679673971531815,1170680017803796999,
--                        1170680064872276512);
--   INSERT INTO sys_user_role (user_id, role_id) VALUES (1, 1);
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务账号角色绑定 ----------
INSERT INTO sys_user_role (user_id, role_id)
SELECT u.user_id, r.role_id
FROM (
    SELECT 1170679673971531799 AS user_id, '0606019' AS user_name, 'sales_manager' AS role_key
    UNION ALL SELECT 1170679673971531810, '0804027', 'salesperson'
    UNION ALL SELECT 1170679673971531815, '0809024', 'salesperson'
    UNION ALL SELECT 1170680017803796999, '2007002', 'salesperson'
    UNION ALL SELECT 1170680064872276512, '2305001', 'salesperson'
) t
JOIN sys_user u
  ON u.user_id = t.user_id
 AND u.user_name = t.user_name
 AND u.status = '0'
 AND u.del_flag = '0'
JOIN sys_role r
  ON r.role_key = t.role_key
 AND r.status = '0'
 AND r.del_flag = '0'
WHERE NOT EXISTS (
    SELECT 1 FROM sys_user_role x
    WHERE x.user_id = u.user_id AND x.role_id = r.role_id
);

-- ---------- 2) 清理孤儿角色绑定 ----------
DELETE ur
FROM sys_user_role ur
LEFT JOIN sys_user u ON u.user_id = ur.user_id
WHERE ur.user_id = 1
  AND ur.role_id = 1
  AND u.user_id IS NULL;

-- ---------- 3) 后置校验（只读） ----------
SELECT u.user_name, u.cn_name, r.role_key, 'BOUND' AS chk
FROM sys_user_role ur
JOIN sys_user u ON u.user_id = ur.user_id
JOIN sys_role r ON r.role_id = ur.role_id
WHERE ur.user_id IN (1170679673971531799,1170679673971531810,
                     1170679673971531815,1170680017803796999,
                     1170680064872276512)
ORDER BY r.role_key, u.user_name;

SELECT COUNT(*) AS orphan_role_binding_cnt
FROM sys_user_role ur
LEFT JOIN sys_user u ON u.user_id = ur.user_id
WHERE u.user_id IS NULL;
