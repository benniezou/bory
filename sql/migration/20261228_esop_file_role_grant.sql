-- 20261228_esop_file_role_grant.sql
-- MES ESOP v1：为持有 ESOP 证据上传权限的角色补齐业务级统一文件权限（幂等）
-- 背景：ESOP 证据采集走 DMS 统一上传接口（POST /common/v1/files/upload，需 common:file:upload），
--   20261228_esop_v1_seed.sql 只登记 mes:esop:evidence:upload 菜单权限且不写 sys_role_menu；
--   20261220_unified_file_menu.sql 仅将 7950-7958 授予超级管理员角色 1。
-- 本脚本沿用 20261220_unified_file_menu_role_grant.sql 的授权模式：
--   凡持有 mes:esop:evidence:upload 的角色，同步补齐业务级文件权限 7950-7955
--   （7950 文件管理查询 / 7951 上传 / 7952 绑定 / 7953 解绑 / 7954 下载 / 7955 预览）；
--   管理端权限（7956 admin / 7957 cleanup / 7958 restore）不随业务角色授予。
-- 执行顺序：须先完成 ESOP 菜单权限的角色映射再执行；若之后新增持有证据上传权限的角色，可重复执行本脚本补齐（幂等）。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE menu_id BETWEEN 7950 AND 7955 AND role_id <> 1;
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, n.menu_id
FROM sys_role_menu rm
JOIN sys_menu em ON em.menu_id = rm.menu_id AND em.perms = 'mes:esop:evidence:upload'
JOIN (
    SELECT 7950 AS menu_id
    UNION ALL SELECT 7951
    UNION ALL SELECT 7952
    UNION ALL SELECT 7953
    UNION ALL SELECT 7954
    UNION ALL SELECT 7955
) n
WHERE EXISTS (SELECT 1 FROM sys_role r WHERE r.role_id = rm.role_id)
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

SELECT rm.role_id, COUNT(*) AS esop_evidence_upload_perm_cnt
FROM sys_role_menu rm
JOIN sys_menu m ON m.menu_id = rm.menu_id
WHERE m.perms = 'mes:esop:evidence:upload'
GROUP BY rm.role_id
ORDER BY rm.role_id;
