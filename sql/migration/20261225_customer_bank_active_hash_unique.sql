-- 20261225_customer_bank_active_hash_unique.sql
-- R10-D P2-1（R7-2）：customer_bank 补「同客户同账号哈希」DB 唯一兜底（支持逻辑删除后重建）
--   语义：仅未删除行（del_flag='0'）在 active_bank_account_hash 生成列上有值，
--         唯一键 uk_bank_active_hash(customer_id, active_bank_account_hash) 拦截并发双写；
--         已软删行（del_flag='2'）生成列为 NULL，不参与唯一约束，历史行可并存、可重建并重复软删循环。
--   旧索引 idx_bank_hash 为普通索引，保留不改名；原 uk_bank_default 仍负责默认账户唯一。
--   注意：新增 STORED 生成列会触发 customer_bank 表重建，禁止直接假定 LOCK=NONE，
--         需在维护窗口执行并先测量锁时长。
-- 执行前只读预检（有重复需先业务清理）：
--   SELECT customer_id, bank_account_hash, COUNT(*) AS cnt
--     FROM customer_bank
--    WHERE del_flag = '0' AND bank_account_hash IS NOT NULL
--    GROUP BY customer_id, bank_account_hash HAVING COUNT(*) > 1;
-- 幂等：全部 DDL 经 information_schema 判定后动态执行，可重复执行。
-- 回滚（确认无业务影响时）：
--   ALTER TABLE customer_bank DROP INDEX uk_bank_active_hash, DROP COLUMN active_bank_account_hash;
SET NAMES utf8mb4;

SET @col_exists := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'customer_bank'
    AND COLUMN_NAME = 'active_bank_account_hash'
);
SET @ddl := IF(
  @col_exists = 0,
  'ALTER TABLE `customer_bank` ADD COLUMN `active_bank_account_hash` CHAR(64) GENERATED ALWAYS AS (CASE WHEN `del_flag` = ''0'' THEN `bank_account_hash` ELSE NULL END) STORED COMMENT ''生效银行账号唯一守卫（仅未删除行有值）''',
  'SELECT ''customer_bank.active_bank_account_hash exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'customer_bank'
    AND INDEX_NAME = 'uk_bank_active_hash'
);
SET @ddl := IF(
  @idx_exists = 0,
  'ALTER TABLE `customer_bank` ADD UNIQUE INDEX `uk_bank_active_hash` (`customer_id`, `active_bank_account_hash`)',
  'SELECT ''customer_bank.uk_bank_active_hash exists'' AS msg'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ============ 自校验（只读，执行后跑） ============
-- SELECT index_name, non_unique, GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols
--   FROM information_schema.statistics
--  WHERE table_schema = DATABASE() AND table_name = 'customer_bank'
--  GROUP BY index_name, non_unique
--  ORDER BY index_name;
