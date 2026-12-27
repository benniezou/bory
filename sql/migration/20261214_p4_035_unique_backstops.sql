-- 20261214_p4_035_unique_backstops.sql
-- P4-035（用户裁决 2026-12-14：优先组 6 项）：应用层唯一校验的数据库兜底。
-- 覆盖：sys_role.role_key、sys_role.role_name、sys_dept.(dept_name,parent_id)、
--       sys_post.post_code、sys_post.post_name、sys_config.config_key。
-- 软删语义：sys_role / sys_dept 含 del_flag，采用函数式唯一索引
--   UNIQUE ((IF(del_flag='0', col, NULL)))——活跃行参与唯一约束，
--   软删（del_flag<>'0'）行表达式为 NULL 不参与约束，软删后同键可复用；
--   sys_post / sys_config 无软删列，直接普通 UNIQUE。
-- 算法说明：ADD STORED 生成列与函数式索引在 MySQL 9.7 均不支持 INPLACE（ERROR 1845/1846），
--   必须 COPY 重建；本组表极小（sys_role 4 行 / sys_dept 62 行），COPY + LOCK=SHARED
--   秒级完成、仅阻塞写，维护窗口内可接受。选用函数式索引避免向业务表引入可见生成列。
-- 执行前必须：
--   1) 决策 D-035 已批准（优先组 6 项；其余 7 项另行专项）；
--   2) 预检（活跃行重复计数均应为 0，2026-12-14 实测全 0）：
--      SELECT role_key, COUNT(*) FROM sys_role WHERE del_flag='0' GROUP BY role_key HAVING COUNT(*)>1;
--      SELECT role_name, COUNT(*) FROM sys_role WHERE del_flag='0' GROUP BY role_name HAVING COUNT(*)>1;
--      SELECT dept_name, parent_id, COUNT(*) FROM sys_dept WHERE del_flag='0' GROUP BY dept_name, parent_id HAVING COUNT(*)>1;
--      SELECT post_code, COUNT(*) FROM sys_post GROUP BY post_code HAVING COUNT(*)>1;
--      SELECT post_name, COUNT(*) FROM sys_post GROUP BY post_name HAVING COUNT(*)>1;
--      SELECT config_key, COUNT(*) FROM sys_config GROUP BY config_key HAVING COUNT(*)>1;
--   3) DDL 评审（deploy/runbooks/ddl-review-checklist.md）与隔离库 zz_p4w5_1214 演练通过；
--   4) 经维护窗口授权后执行，并用 deploy/scripts/register-migration.sh 登记 sys_schema_migration。
-- 回滚：
--   ALTER TABLE `sys_role` DROP INDEX `uk_gd_sys_role_role_key`, DROP INDEX `uk_gd_sys_role_role_name`;
--   ALTER TABLE `sys_dept` DROP INDEX `uk_gd_sys_dept_name_parent`;
--   ALTER TABLE `sys_post` DROP INDEX `uk_sys_post_post_code`, DROP INDEX `uk_sys_post_post_name`;
--   ALTER TABLE `sys_config` DROP INDEX `uk_sys_config_config_key`;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_role' AND index_name = 'uk_gd_sys_role_role_key');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_role` ADD UNIQUE KEY `uk_gd_sys_role_role_key` ((IF(`del_flag` = ''0'', `role_key`, NULL))), LOCK=SHARED',
  'SELECT ''uk_gd_sys_role_role_key already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_role' AND index_name = 'uk_gd_sys_role_role_name');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_role` ADD UNIQUE KEY `uk_gd_sys_role_role_name` ((IF(`del_flag` = ''0'', `role_name`, NULL))), LOCK=SHARED',
  'SELECT ''uk_gd_sys_role_role_name already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_dept' AND index_name = 'uk_gd_sys_dept_name_parent');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_dept` ADD UNIQUE KEY `uk_gd_sys_dept_name_parent` ((IF(`del_flag` = ''0'', `dept_name`, NULL)), (IF(`del_flag` = ''0'', `parent_id`, NULL))), LOCK=SHARED',
  'SELECT ''uk_gd_sys_dept_name_parent already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_post' AND index_name = 'uk_sys_post_post_code');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_post` ADD UNIQUE KEY `uk_sys_post_post_code` (`post_code`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''uk_sys_post_post_code already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_post' AND index_name = 'uk_sys_post_post_name');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_post` ADD UNIQUE KEY `uk_sys_post_post_name` (`post_name`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''uk_sys_post_post_name already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_config' AND index_name = 'uk_sys_config_config_key');
SET @ddl := IF(@idx_exists = 0,
  'ALTER TABLE `sys_config` ADD UNIQUE KEY `uk_sys_config_config_key` (`config_key`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''uk_sys_config_config_key already exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
