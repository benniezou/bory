-- 20261213_sys_user_user_name_active_unique.sql
-- P4-030（方案 B，仅当业务明确要求“软删除后可复用登录名”时使用）。
-- 语义：只约束 del_flag='0' 的活动行；已删除行 user_name_active 为 NULL，不参与唯一约束。
-- 注意：生成列会触发表重建，禁止直接在生产假定 LOCK=NONE；必须在 scratch 测量锁时长，
--       并在维护窗口执行。
-- 执行前必须：
--   1) 业务裁决 D-030-2 选择 B 并批准；
--   2) 预检仅针对活动行：
--      SELECT user_name, COUNT(*) FROM sys_user WHERE del_flag = '0' GROUP BY user_name HAVING COUNT(*) > 1;
--      SELECT LOWER(user_name), COUNT(*) FROM sys_user WHERE del_flag = '0' GROUP BY LOWER(user_name) HAVING COUNT(*) > 1;
--   3) DDL 评审与隔离库演练通过；
--   4) 经维护窗口授权后执行，并用 register-migration.sh 登记 sys_schema_migration。
-- 回滚：
--   ALTER TABLE `sys_user` DROP INDEX `uk_sys_user_user_name_active`;
--   ALTER TABLE `sys_user` DROP COLUMN `user_name_active`;

SET @col_exists := (
  SELECT COUNT(*)
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND column_name = 'user_name_active'
);

SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `sys_user` ADD COLUMN `user_name_active` varchar(30) GENERATED ALWAYS AS (CASE WHEN `del_flag` = ''0'' THEN `user_name` ELSE NULL END) STORED',
  'SELECT ''user_name_active already exists'' AS msg'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND index_name = 'uk_sys_user_user_name_active'
);

SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `sys_user` ADD UNIQUE KEY `uk_sys_user_user_name_active` (`user_name_active`)',
  'SELECT ''uk_sys_user_user_name_active already exists'' AS msg'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
