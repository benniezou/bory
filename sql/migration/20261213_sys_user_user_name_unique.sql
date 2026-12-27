-- 20261213_sys_user_user_name_unique.sql
-- P4-030（方案 A，推荐）：sys_user.user_name 全量唯一，已软删除的登录名也不复用。
-- 语义：列排序规则 utf8mb4_general_ci，唯一约束天然大小写不敏感。
-- 执行前必须：
--   1) 业务裁决 D-030-1（不敏感）与 D-030-2（不复用）已批准；
--   2) 执行预检（精确/大小写不敏感均应为 0）：
--      SELECT user_name, COUNT(*) FROM sys_user GROUP BY user_name HAVING COUNT(*) > 1;
--      SELECT LOWER(user_name), COUNT(*) FROM sys_user GROUP BY LOWER(user_name) HAVING COUNT(*) > 1;
--   3) DDL 评审（deploy/runbooks/ddl-review-checklist.md）与隔离库演练通过；
--   4) 经维护窗口授权后执行，并用 register-migration.sh 登记 sys_schema_migration。
-- 回滚：ALTER TABLE `sys_user` DROP INDEX `uk_sys_user_user_name`;

SET @idx_exists := (
  SELECT COUNT(*)
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND index_name = 'uk_sys_user_user_name'
);

SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `sys_user` ADD UNIQUE KEY `uk_sys_user_user_name` (`user_name`), ALGORITHM=INPLACE, LOCK=NONE',
  'SELECT ''uk_sys_user_user_name already exists'' AS msg'
);

PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
