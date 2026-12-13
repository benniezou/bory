-- 20261213_q156_request_idempotency.sql
-- Q156 / SM-5.12-001：阶段 5.7 请求级幂等整改落库前置——7 张业务单据表增加客户端请求号
--   request_id 列 + 唯一索引（幂等写法，可安全重复执行）。
-- 执行库：aerps（主库 mysql 容器，127.0.0.1:3306，MySQL 9.7）。
--
-- 备份（执行前必做，沿用 backups/ 目录惯例；本脚本只加可空列与唯一键，仍要求先备份）：
--   mysqldump --single-transaction aerps purchase_receipt inv_receipt inv_issue \
--     fm_ap_payment fm_ar_receipt fm_ap_writeoff fm_ar_writeoff \
--     | gzip > deploy/backups/20261213_aerps_request_idempotency_prefx.sql.gz
--
-- 原因：DOC-5.12-16 §6.5 正式库落地未满足——超时重试/重复点击在 @RepeatSubmit 5 秒窗口外
--   会生成第二张单据，随后各自过账造成重复库存/财务副作用；单号唯一只防同号，不防重复提交。
--   方案为前端每次「点击提交」生成唯一 requestId、重试携带同值，服务端按 requestId 判重
--   返回首次结果，本脚本落 request_id 列并以唯一索引兜底并发穿透。
--   原 20261212_request_idempotency.sql 仅存在于未并入 main 的 fix/p1-20261212 分支且为裸
--   ALTER（二次执行报 duplicate column / duplicate key），本脚本改写为 information_schema
--   守卫式动态 SQL。应用侧消费 request_id 的 Java 实现属 Q152 补丁，不在本单范围；
--   凭证模板种子（20261212_business_voucher_templates）属 SM-5.10-006/Q155，需财务裁定，不在本单。
--
-- 幂等：加列按 information_schema.columns 守卫、加唯一键按 information_schema.statistics
--   守卫（沿用 20261213_q091 / 20261213_q119 的 PREPARE 惯例），重复执行为跳过空操作。
--   列可空，未携带 requestId 的旧客户端行为不变；NULL 不参与唯一冲突。
-- 回滚（逐表）：
--   ALTER TABLE purchase_receipt DROP INDEX uk_purchase_receipt_request, DROP COLUMN request_id;
--   ALTER TABLE inv_receipt      DROP INDEX uk_inv_receipt_request,      DROP COLUMN request_id;
--   ALTER TABLE inv_issue        DROP INDEX uk_inv_issue_request,        DROP COLUMN request_id;
--   ALTER TABLE fm_ap_payment    DROP INDEX uk_fm_ap_payment_request,    DROP COLUMN request_id;
--   ALTER TABLE fm_ar_receipt    DROP INDEX uk_fm_ar_receipt_request,    DROP COLUMN request_id;
--   ALTER TABLE fm_ap_writeoff   DROP INDEX uk_fm_ap_writeoff_request,   DROP COLUMN request_id;
--   ALTER TABLE fm_ar_writeoff   DROP INDEX uk_fm_ar_writeoff_request,   DROP COLUMN request_id;
-- 执行后：按既有纪律用 deploy/scripts/register-migration.sh 登记 sys_schema_migration 账本，
--   并复跑「下单→收货→入库→凭证」链路验证（凭证模板部分待 Q155 裁定后另验）。

SET NAMES utf8mb4;

-- ============================================================
-- 1) purchase_receipt 创建幂等键（存量约 23.6 万行，为本单最大表，见回报注意点）
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt'
                        AND column_name = 'request_id'),
              'SELECT ''purchase_receipt.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_receipt` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（创建幂等键）'' AFTER `receipt_no`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt'
                        AND index_name = 'uk_purchase_receipt_request'),
              'SELECT ''uk_purchase_receipt_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `purchase_receipt` ADD UNIQUE KEY `uk_purchase_receipt_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 2) inv_receipt 创建幂等键
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'inv_receipt'
                        AND column_name = 'request_id'),
              'SELECT ''inv_receipt.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `inv_receipt` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（创建幂等键）'' AFTER `receipt_no`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'inv_receipt'
                        AND index_name = 'uk_inv_receipt_request'),
              'SELECT ''uk_inv_receipt_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `inv_receipt` ADD UNIQUE KEY `uk_inv_receipt_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 3) inv_issue 创建幂等键
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'inv_issue'
                        AND column_name = 'request_id'),
              'SELECT ''inv_issue.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `inv_issue` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（创建幂等键）'' AFTER `issue_no`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'inv_issue'
                        AND index_name = 'uk_inv_issue_request'),
              'SELECT ''uk_inv_issue_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `inv_issue` ADD UNIQUE KEY `uk_inv_issue_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 4) fm_ap_payment 创建幂等键
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ap_payment'
                        AND column_name = 'request_id'),
              'SELECT ''fm_ap_payment.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `fm_ap_payment` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（创建幂等键）'' AFTER `payment_no`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ap_payment'
                        AND index_name = 'uk_fm_ap_payment_request'),
              'SELECT ''uk_fm_ap_payment_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `fm_ap_payment` ADD UNIQUE KEY `uk_fm_ap_payment_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 5) fm_ar_receipt 创建幂等键
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ar_receipt'
                        AND column_name = 'request_id'),
              'SELECT ''fm_ar_receipt.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `fm_ar_receipt` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（创建幂等键）'' AFTER `receipt_no`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ar_receipt'
                        AND index_name = 'uk_fm_ar_receipt_request'),
              'SELECT ''uk_fm_ar_receipt_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `fm_ar_receipt` ADD UNIQUE KEY `uk_fm_ar_receipt_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 6) fm_ap_writeoff 核销幂等键
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ap_writeoff'
                        AND column_name = 'request_id'),
              'SELECT ''fm_ap_writeoff.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `fm_ap_writeoff` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（核销幂等键）'' AFTER `invoice_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ap_writeoff'
                        AND index_name = 'uk_fm_ap_writeoff_request'),
              'SELECT ''uk_fm_ap_writeoff_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `fm_ap_writeoff` ADD UNIQUE KEY `uk_fm_ap_writeoff_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 7) fm_ar_writeoff 核销幂等键
-- ============================================================
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ar_writeoff'
                        AND column_name = 'request_id'),
              'SELECT ''fm_ar_writeoff.request_id 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `fm_ar_writeoff` ADD COLUMN `request_id` varchar(64) DEFAULT NULL COMMENT ''客户端请求号（核销幂等键）'' AFTER `invoice_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_uk := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'fm_ar_writeoff'
                        AND index_name = 'uk_fm_ar_writeoff_request'),
              'SELECT ''uk_fm_ar_writeoff_request 已存在，跳过加索引'' AS skip_add_index',
              'ALTER TABLE `fm_ar_writeoff` ADD UNIQUE KEY `uk_fm_ar_writeoff_request` (`request_id`)')
);
PREPARE st FROM @add_uk; EXECUTE st; DEALLOCATE PREPARE st;

-- ============================================================
-- 8) 只读后置校验（执行后尾校验：应返回 7 行列 + 7 行索引）
-- ============================================================
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_COMMENT
FROM information_schema.columns
WHERE table_schema = DATABASE() AND column_name = 'request_id'
  AND table_name IN ('purchase_receipt','inv_receipt','inv_issue',
                     'fm_ap_payment','fm_ar_receipt','fm_ap_writeoff','fm_ar_writeoff')
ORDER BY TABLE_NAME;

SELECT TABLE_NAME, INDEX_NAME, COLUMN_NAME, NON_UNIQUE
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND index_name LIKE 'uk_%_request'
  AND table_name IN ('purchase_receipt','inv_receipt','inv_issue',
                     'fm_ap_payment','fm_ar_receipt','fm_ap_writeoff','fm_ar_writeoff')
ORDER BY TABLE_NAME;
