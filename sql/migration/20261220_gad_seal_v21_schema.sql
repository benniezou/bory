-- 20261220_gad_seal_v21_schema.sql
-- ADM-09 印章管理系统 V2.1 表结构改造（沿用 gad_ 表名）：
--   1) gad_seal：印章编码自动生成（业务层），仅存保管人员工ID；新增 location_id/updated_by；清理旧字段；
--   2) gad_seal_application：改为 V2.1 申请主档字段（application_no/use_time/reason 等），清理审批旧列；
--   3) gad_seal_application_detail：新增一申请多文件明细表（含币种、期限单位、到期日、手工改期标记）；
--   4) gad_seal_usage_record：实际用印记录独立状态与用印附件字段；清理旧字段。
-- 幂等：所有 DDL 均按 information_schema 守卫 + PREPARE/EXECUTE，可重复执行。
-- 执行前：已备份 gad_seal/gad_seal_application/gad_seal_usage_record/gad_status_log 与编号/菜单表；
-- 正式库三张旧表当前均为 0 行。
-- 回滚：旧结构为空表，可按备份文件恢复；或按旧迁移 20261217_gad09_mail_seal_inspection_schema.sql 重建。
SET NAMES utf8mb4;

-- 0) 迁移前体检（只读）
SELECT 'gad_seal_rows' AS chk, COUNT(*) AS cnt FROM gad_seal
UNION ALL SELECT 'gad_seal_application_rows', COUNT(*) FROM gad_seal_application
UNION ALL SELECT 'gad_seal_usage_record_rows', COUNT(*) FROM gad_seal_usage_record;

-- ============ 1) gad_seal ============
SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'location_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal ADD COLUMN location_id BIGINT NULL COMMENT ''存放地点ID（site.id）'' AFTER custodian_employee_id',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'updated_by');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal ADD COLUMN updated_by BIGINT NULL COMMENT ''最后修改人'' AFTER created_by',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'seal_number');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal DROP COLUMN seal_number', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'applicable_scope');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal DROP COLUMN applicable_scope', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'custodian_name');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal DROP COLUMN custodian_name', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'storage_location_id');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal DROP COLUMN storage_location_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'enabled_date');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal DROP COLUMN enabled_date', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND column_name = 'disabled_date');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal DROP COLUMN disabled_date', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal' AND index_name = 'idx_gad_seal_location');
SET @s := IF(@c = 0, 'ALTER TABLE gad_seal ADD INDEX idx_gad_seal_location (location_id)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============ 2) gad_seal_application ============
SET @old_col := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'seal_application_no');
SET @new_col := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'application_no');
SET @s := IF(@old_col > 0 AND @new_col = 0,
  'ALTER TABLE gad_seal_application CHANGE COLUMN seal_application_no application_no VARCHAR(64) NOT NULL COMMENT ''申请编号（系统自动生成）''',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := IF(@old_col > 0 AND @new_col > 0,
  'ALTER TABLE gad_seal_application DROP COLUMN seal_application_no',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'applicant_employee_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_application ADD COLUMN applicant_employee_id BIGINT NULL COMMENT ''申请人员工ID（HRM）'' AFTER seal_id',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'use_time');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_application ADD COLUMN use_time DATETIME NULL COMMENT ''用印时间'' AFTER department_id',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'reason');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_application ADD COLUMN reason VARCHAR(2000) NULL COMMENT ''用印事由'' AFTER use_time',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'updated_by');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_application ADD COLUMN updated_by BIGINT NULL COMMENT ''最后修改人'' AFTER created_by',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'applicant_id');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN applicant_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'applicant_name');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN applicant_name', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'document_title');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN document_title', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'document_type');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN document_type', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'document_count');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN document_count', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'seal_count');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN seal_count', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'usage_purpose');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN usage_purpose', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'external_party');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN external_party', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'expected_use_at');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN expected_use_at', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'review_result');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN review_result', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'review_comment');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN review_comment', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'reviewed_by');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN reviewed_by', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'reviewed_at');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN reviewed_at', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND column_name = 'applicant_confirmed_at');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_application DROP COLUMN applicant_confirmed_at', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND index_name = 'idx_gad_seal_application_applicant_v2');
SET @s := IF(@c = 0, 'ALTER TABLE gad_seal_application ADD INDEX idx_gad_seal_application_applicant_v2 (applicant_employee_id, application_status)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_application' AND index_name = 'idx_gad_seal_application_use_time');
SET @s := IF(@c = 0, 'ALTER TABLE gad_seal_application ADD INDEX idx_gad_seal_application_use_time (use_time, application_status)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============ 3) gad_seal_application_detail ============
CREATE TABLE IF NOT EXISTS `gad_seal_application_detail` (
  `id` bigint NOT NULL COMMENT '主键（雪花ID）',
  `application_id` bigint NOT NULL COMMENT '用印申请ID（gad_seal_application.id）',
  `counterparty_name` varchar(255) NOT NULL COMMENT '对方名称',
  `document_type` varchar(64) NOT NULL COMMENT '文件类型',
  `document_amount` decimal(18,2) NOT NULL COMMENT '合同/文件金额',
  `currency_code` varchar(16) NOT NULL COMMENT '币种编码（md_currency.currency_code）',
  `start_date` date NOT NULL COMMENT '合同起始日',
  `contract_term` int NOT NULL COMMENT '合同期限值（正整数）',
  `contract_term_unit` varchar(16) NOT NULL COMMENT '期限单位：YEAR/MONTH/DAY',
  `expiry_date` date NOT NULL COMMENT '到期日（自动计算或手工调整）',
  `expiry_manual_flag` tinyint NOT NULL DEFAULT 0 COMMENT '到期日是否手工调整：0否 1是',
  `document_file_relation_id` bigint NULL COMMENT '文件附件关系ID（gad_file_relation.id）',
  `remark` varchar(1000) NULL COMMENT '备注',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '排序号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_gad_seal_app_detail_app` (`application_id`),
  KEY `idx_gad_seal_app_detail_currency` (`currency_code`),
  KEY `idx_gad_seal_app_detail_expiry` (`expiry_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用印申请文件明细（一申请多文件）';

-- ============ 4) gad_seal_usage_record ============
SET @old_col := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'usage_remark');
SET @new_col := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'remark');
SET @s := IF(@old_col > 0 AND @new_col = 0,
  'ALTER TABLE gad_seal_usage_record CHANGE COLUMN usage_remark remark VARCHAR(1000) NULL COMMENT ''备注''',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
SET @s := IF(@old_col > 0 AND @new_col > 0,
  'ALTER TABLE gad_seal_usage_record DROP COLUMN usage_remark',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'usage_time');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN usage_time DATETIME NULL COMMENT ''实际用印时间'' AFTER seal_id',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'operator_employee_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN operator_employee_id BIGINT NULL COMMENT ''用印经办人员工ID（HRM）'' AFTER usage_time',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'witness_employee_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN witness_employee_id BIGINT NULL COMMENT ''见证人员工ID（HRM，可选）'' AFTER operator_employee_id',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'usage_status');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN usage_status VARCHAR(24) NOT NULL DEFAULT ''PENDING'' COMMENT ''用印记录状态：PENDING/IN_PROGRESS/COMPLETED/CANCELLED'' AFTER usage_result',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'usage_file_relation_id');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN usage_file_relation_id BIGINT NULL COMMENT ''实际用印附件关系ID（gad_file_relation.id）'' AFTER usage_status',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'created_by');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN created_by BIGINT NULL COMMENT ''创建人'' AFTER usage_file_relation_id',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'updated_by');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN updated_by BIGINT NULL COMMENT ''最后修改人'' AFTER created_by',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'updated_at');
SET @s := IF(@c = 0,
  'ALTER TABLE gad_seal_usage_record ADD COLUMN updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''更新时间'' AFTER created_at',
  'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

UPDATE gad_seal_usage_record SET usage_result = 'SUCCESS' WHERE usage_result = 'COMPLETED';
UPDATE gad_seal_usage_record SET usage_result = 'FAILED' WHERE usage_result IN ('VOID', 'ABNORMAL');

SET @s := 'ALTER TABLE gad_seal_usage_record MODIFY COLUMN usage_result VARCHAR(24) NOT NULL DEFAULT ''SUCCESS'' COMMENT ''用印结果：SUCCESS/INCOMPLETE/FAILED/OTHER''';
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'document_title');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN document_title', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'actual_seal_count');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN actual_seal_count', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'used_by');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN used_by', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'witnessed_by');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN witnessed_by', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'used_at');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN used_at', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'usage_location_id');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN usage_location_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND column_name = 'document_file_relation_id');
SET @s := IF(@c > 0, 'ALTER TABLE gad_seal_usage_record DROP COLUMN document_file_relation_id', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND index_name = 'idx_gad_seal_usage_seal_time');
SET @s := IF(@c = 0, 'ALTER TABLE gad_seal_usage_record ADD INDEX idx_gad_seal_usage_seal_time (seal_id, usage_time)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'gad_seal_usage_record' AND index_name = 'idx_gad_seal_usage_app_status');
SET @s := IF(@c = 0, 'ALTER TABLE gad_seal_usage_record ADD INDEX idx_gad_seal_usage_app_status (application_id, usage_status)', 'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

-- ============ 5) 后置校验（只读） ============
SELECT table_name, column_name, column_type, is_nullable
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name IN ('gad_seal', 'gad_seal_application', 'gad_seal_application_detail', 'gad_seal_usage_record')
ORDER BY table_name, ordinal_position;

SELECT 'gad_seal' AS tbl, COUNT(*) AS cnt FROM gad_seal
UNION ALL SELECT 'gad_seal_application', COUNT(*) FROM gad_seal_application
UNION ALL SELECT 'gad_seal_application_detail', COUNT(*) FROM gad_seal_application_detail
UNION ALL SELECT 'gad_seal_usage_record', COUNT(*) FROM gad_seal_usage_record;
