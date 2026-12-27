-- 20261214_p4_031_sys_user_indexes.sql
-- P4-031（用户裁决 2026-12-14：只加普通索引）：sys_user 补 phone/email/dept 三组校验热点普通索引。
-- 语义：三项均非唯一约束——手机/邮箱唯一性仍由应用层 checkPhoneUnique/checkEmailUnique 保证；
--       存量邮箱重复 1 组（2 个活跃账号同邮箱）维持不动，存量清理不在本迁移范围。
-- 执行前必须：
--   1) 决策 D-031 已批准（只加普通索引，不建唯一、不动存量数据）；
--   2) 预检（行数基线）：SELECT COUNT(*) FROM sys_user;（2026-12-14 基线 11,062）
--   3) DDL 评审（deploy/runbooks/ddl-review-checklist.md）与隔离库 zz_p4w5_1214 演练通过；
--   4) 经维护窗口授权后执行，并用 deploy/scripts/register-migration.sh 登记 sys_schema_migration。
-- 回滚：
--   ALTER TABLE `sys_user` DROP INDEX `idx_sys_user_phone_del`;
--   ALTER TABLE `sys_user` DROP INDEX `idx_sys_user_email_del`;
--   ALTER TABLE `sys_user` DROP INDEX `idx_sys_user_dept_del`;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND index_name = 'idx_sys_user_phone_del');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_user` ADD INDEX `idx_sys_user_phone_del` (`phone_number`, `del_flag`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''idx_sys_user_phone_del already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND index_name = 'idx_sys_user_email_del');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_user` ADD INDEX `idx_sys_user_email_del` (`email`, `del_flag`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''idx_sys_user_email_del already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_user' AND index_name = 'idx_sys_user_dept_del');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_user` ADD INDEX `idx_sys_user_dept_del` (`dept_id`, `del_flag`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''idx_sys_user_dept_del already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
