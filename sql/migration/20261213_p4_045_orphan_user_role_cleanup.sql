-- 20261213_p4_045_orphan_user_role_cleanup.sql
-- P4-045：清理 sys_user_role 中 user_id 或 role_id 已不存在的孤儿授权。
-- 状态：未执行。需维护窗口单独授权；本脚本默认 ROLLBACK，核对后再改 COMMIT。
-- 2026-12-13 只读预检（aerps）：orphan_user_role=1，orphan_role_ref=0，total_user_role=1；
--   唯一孤儿行为 user_id=1（admin 实际 user_id=1170679673971531779）。
-- 执行前：
--   1) 重跑下方只读预检并留存输出；
--   2) 确认没有业务方依赖 user_id=1 的历史授权；
--   3) 备份 sys_user_role（临时表或 mysqldump）。

-- 只读预检
SELECT ur.user_id, ur.role_id
FROM sys_user_role ur
LEFT JOIN sys_user u ON u.user_id = ur.user_id
LEFT JOIN sys_role r ON r.role_id = ur.role_id
WHERE u.user_id IS NULL OR r.role_id IS NULL;

START TRANSACTION;

CREATE TEMPORARY TABLE tmp_p4045_orphan_user_role AS
SELECT ur.user_id, ur.role_id
FROM sys_user_role ur
LEFT JOIN sys_user u ON u.user_id = ur.user_id
LEFT JOIN sys_role r ON r.role_id = ur.role_id
WHERE u.user_id IS NULL OR r.role_id IS NULL;

SELECT * FROM tmp_p4045_orphan_user_role;

DELETE ur
FROM sys_user_role ur
LEFT JOIN sys_user u ON u.user_id = ur.user_id
LEFT JOIN sys_role r ON r.role_id = ur.role_id
WHERE u.user_id IS NULL OR r.role_id IS NULL;

SELECT ROW_COUNT() AS deleted_rows;

SELECT COUNT(*) AS remaining_orphans
FROM sys_user_role ur
LEFT JOIN sys_user u ON u.user_id = ur.user_id
LEFT JOIN sys_role r ON r.role_id = ur.role_id
WHERE u.user_id IS NULL OR r.role_id IS NULL;

-- 核对 deleted_rows 与 tmp_p4045_orphan_user_role 行数一致、remaining_orphans=0 后：
-- COMMIT;
-- 未获授权或核对不符时保持回滚：
ROLLBACK;
