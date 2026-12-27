-- 20261219_gad_company_id_drop.sql
-- 背景：GAD 全域单公司化——GAD 不再分配/维护 company_id，地点主档（site）为唯一基准。
-- 范围：GAD 归属表共 278 张（gad_* 245 + asset_* 23 + md_equipment* 9 + eam_equipment 1），
--   每张表的 company_id 列整体移除；HR/PM/QMS/系统表不在本次范围。
-- 依赖处理：
--   1) asset_depreciation.period_active_key 生成列原表达式含 company_id，改为单公司口径
--      （活着的 NORMAL 批次直接取 period_month），保留 uk_depreciation_active_period 账期闸门；
--   2) gad_service_provider_category.scope_key（ifnull(company_id,0)）及依赖它的唯一键移除，
--      改为单公司/集团统一口径：uk_gad_sp_category_code(category_code)、
--      uk_gad_sp_category_parent_name(parent_owner_key,name_key)、idx_gad_sp_category_enabled(enabled)；
--   3) 视图 v_gad_purchase_ledger 重建为不含 company_id 列（其余列口径不变）。
-- 执行前备份：deploy/backups/20261219_gad_company_id_before_drop.sql.gz（含 .sha256）
--   （278 张表数据 + 视图定义；mysqldump --skip-lock-tables --no-tablespaces）。
-- 幂等：全部 DDL 以 information_schema 判定后动态执行，可重复执行。
-- 回滚：从备份恢复受影响表/视图；代码回滚需与备份配套。
SET NAMES utf8mb4;

-- ============ 1. asset_depreciation：重建账期闸门生成列 ============

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND INDEX_NAME = 'uk_depreciation_active_period');
SET @ddl := IF(@idx_exists > 0, 'ALTER TABLE `asset_depreciation` DROP INDEX `uk_depreciation_active_period`', 'SELECT ''asset_depreciation.uk_depreciation_active_period absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @old_gen := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND COLUMN_NAME = 'period_active_key' AND GENERATION_EXPRESSION LIKE '%company_id%');
SET @ddl := IF(@old_gen > 0, 'ALTER TABLE `asset_depreciation` DROP COLUMN `period_active_key`', 'SELECT ''asset_depreciation.period_active_key old absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_depreciation` DROP COLUMN `company_id`', 'SELECT ''asset_depreciation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @gen_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND COLUMN_NAME = 'period_active_key');
SET @ddl := IF(@gen_exists = 0, 'ALTER TABLE `asset_depreciation` ADD COLUMN `period_active_key` varchar(32) GENERATED ALWAYS AS (if((batch_type = ''NORMAL'' and batch_status in (''RUNNING'',''POSTED'')), period_month, NULL)) STORED COMMENT ''账期闸门（仅活着的正常批次有值）''', 'SELECT ''asset_depreciation.period_active_key new exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND INDEX_NAME = 'uk_depreciation_active_period');
SET @ddl := IF(@idx_exists = 0, 'ALTER TABLE `asset_depreciation` ADD UNIQUE INDEX `uk_depreciation_active_period` (`period_active_key`)', 'SELECT ''asset_depreciation.uk_depreciation_active_period exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;


-- ============ 2. gad_service_provider_category：移除 scope_key 并重建单公司唯一约束 ============

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND INDEX_NAME = 'uk_gad_sp_category_scope_code');
SET @ddl := IF(@idx_exists > 0, 'ALTER TABLE `gad_service_provider_category` DROP INDEX `uk_gad_sp_category_scope_code`', 'SELECT ''gad_service_provider_category.uk_gad_sp_category_scope_code absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND INDEX_NAME = 'uk_gad_sp_category_parent_name');
SET @ddl := IF(@idx_exists > 0, 'ALTER TABLE `gad_service_provider_category` DROP INDEX `uk_gad_sp_category_parent_name`', 'SELECT ''gad_service_provider_category.uk_gad_sp_category_parent_name absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND INDEX_NAME = 'idx_gad_sp_category_company_enabled');
SET @ddl := IF(@idx_exists > 0, 'ALTER TABLE `gad_service_provider_category` DROP INDEX `idx_gad_sp_category_company_enabled`', 'SELECT ''gad_service_provider_category.idx_gad_sp_category_company_enabled absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND COLUMN_NAME = 'scope_key');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_provider_category` DROP COLUMN `scope_key`', 'SELECT ''gad_service_provider_category.scope_key absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_provider_category` DROP COLUMN `company_id`', 'SELECT ''gad_service_provider_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND INDEX_NAME = 'uk_gad_sp_category_code');
SET @ddl := IF(@idx_exists = 0, 'ALTER TABLE `gad_service_provider_category` ADD UNIQUE INDEX `uk_gad_sp_category_code` (`category_code`)', 'SELECT ''gad_service_provider_category.uk_gad_sp_category_code exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND INDEX_NAME = 'uk_gad_sp_category_parent_name');
SET @ddl := IF(@idx_exists = 0, 'ALTER TABLE `gad_service_provider_category` ADD UNIQUE INDEX `uk_gad_sp_category_parent_name` (`parent_owner_key`,`name_key`)', 'SELECT ''gad_service_provider_category.uk_gad_sp_category_parent_name exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @idx_exists := (SELECT COUNT(*) FROM information_schema.STATISTICS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND INDEX_NAME = 'idx_gad_sp_category_enabled');
SET @ddl := IF(@idx_exists = 0, 'ALTER TABLE `gad_service_provider_category` ADD INDEX `idx_gad_sp_category_enabled` (`enabled`)', 'SELECT ''gad_service_provider_category.idx_gad_sp_category_enabled exists'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;


-- ============ 3. 视图 v_gad_purchase_ledger：移除 company_id 投影 ============
CREATE OR REPLACE ALGORITHM=UNDEFINED SQL SECURITY DEFINER VIEW `v_gad_purchase_ledger` AS
select `c`.`request_id` AS `request_id`,`c`.`id` AS `execution_id`,`c`.`execution_no` AS `execution_no`,`c`.`task_id` AS `task_id`,`c`.`supplier_id` AS `supplier_id`,`c`.`supplier_name_snapshot` AS `supplier_name_snapshot`,`c`.`executor_id` AS `executor_id`,`c`.`purchase_date` AS `purchase_date`,date_format(`c`.`purchase_date`,'%Y%m') AS `period_key`,`c`.`currency_code` AS `currency_code`,`c`.`amount` AS `procurement_amount`,cast(NULL as decimal(20,6)) AS `acceptance_amount`,cast(NULL as decimal(20,6)) AS `invoice_amount`,cast(NULL as decimal(20,6)) AS `payment_amount`,'CONFIRMED' AS `amount_basis`,`c`.`execution_type` AS `execution_type`,`c`.`po_ref_no` AS `po_ref_no`
from `gad_purchase_execution` `c` where ((`c`.`del_flag` = '0') and (`c`.`status` in ('CONFIRMED','REVERSED')));

-- ============ 4. 全量 GAD 归属表移除 company_id（278 张，幂等） ============

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_camera_info' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_camera_info` DROP COLUMN `company_id`', 'SELECT ''asset_camera_info.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_camera_snapshot' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_camera_snapshot` DROP COLUMN `company_id`', 'SELECT ''asset_camera_snapshot.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_capitalization' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_capitalization` DROP COLUMN `company_id`', 'SELECT ''asset_capitalization.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_change_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_change_record` DROP COLUMN `company_id`', 'SELECT ''asset_change_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_computer_config_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_computer_config_history` DROP COLUMN `company_id`', 'SELECT ''asset_computer_config_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_computer_info' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_computer_info` DROP COLUMN `company_id`', 'SELECT ''asset_computer_info.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_computer_repair_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_computer_repair_record` DROP COLUMN `company_id`', 'SELECT ''asset_computer_repair_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation_detail' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_depreciation_detail` DROP COLUMN `company_id`', 'SELECT ''asset_depreciation_detail.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_equipment_info' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_equipment_info` DROP COLUMN `company_id`', 'SELECT ''asset_equipment_info.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_equipment_product_relation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_equipment_product_relation` DROP COLUMN `company_id`', 'SELECT ''asset_equipment_product_relation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_info' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_info` DROP COLUMN `company_id`', 'SELECT ''asset_info.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_inspection_record_detail' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_inspection_record_detail` DROP COLUMN `company_id`', 'SELECT ''asset_inspection_record_detail.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_inspection_template_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_inspection_template_item` DROP COLUMN `company_id`', 'SELECT ''asset_inspection_template_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_place_bak_20261203' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_place_bak_20261203` DROP COLUMN `company_id`', 'SELECT ''asset_place_bak_20261203.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_purchase_relation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_purchase_relation` DROP COLUMN `company_id`', 'SELECT ''asset_purchase_relation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_scrap_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_scrap_record` DROP COLUMN `company_id`', 'SELECT ''asset_scrap_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_server_config_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_server_config_history` DROP COLUMN `company_id`', 'SELECT ''asset_server_config_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_server_disk' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_server_disk` DROP COLUMN `company_id`', 'SELECT ''asset_server_disk.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_server_info' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_server_info` DROP COLUMN `company_id`', 'SELECT ''asset_server_info.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_server_network' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_server_network` DROP COLUMN `company_id`', 'SELECT ''asset_server_network.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_server_service' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_server_service` DROP COLUMN `company_id`', 'SELECT ''asset_server_service.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_surveillance_device' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `asset_surveillance_device` DROP COLUMN `company_id`', 'SELECT ''asset_surveillance_device.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'eam_equipment' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `eam_equipment` DROP COLUMN `company_id`', 'SELECT ''eam_equipment.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_affair_file' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_admin_affair_file` DROP COLUMN `company_id`', 'SELECT ''gad_admin_affair_file.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_affair_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_admin_affair_history` DROP COLUMN `company_id`', 'SELECT ''gad_admin_affair_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_plan' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_admin_inspection_plan` DROP COLUMN `company_id`', 'SELECT ''gad_admin_inspection_plan.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_admin_inspection_record` DROP COLUMN `company_id`', 'SELECT ''gad_admin_inspection_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_admin_inspection_rectification' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_admin_inspection_rectification` DROP COLUMN `company_id`', 'SELECT ''gad_admin_inspection_rectification.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_arrival' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_arrival` DROP COLUMN `company_id`', 'SELECT ''gad_arrival.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_arrival_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_arrival_item` DROP COLUMN `company_id`', 'SELECT ''gad_arrival_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_business_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_business_exception` DROP COLUMN `company_id`', 'SELECT ''gad_business_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen` DROP COLUMN `company_id`', 'SELECT ''gad_canteen.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_area' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_area` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_area.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_business_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_business_history` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_business_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_daily_statistics' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_daily_statistics` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_daily_statistics.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_dish' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_dish` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_dish.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_dish_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_dish_category` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_dish_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_eligibility_rule' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_eligibility_rule` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_eligibility_rule.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_employee_eligibility' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_employee_eligibility` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_employee_eligibility.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_employee_subsidy' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_employee_subsidy` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_employee_subsidy.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_expense' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_expense` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_expense.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_expense_sync_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_expense_sync_log` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_expense_sync_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_meal_import_batch' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_meal_import_batch` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_meal_import_batch.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_meal_period' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_meal_period` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_meal_period.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_meal_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_meal_record` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_meal_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_meal_reversal' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_meal_reversal` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_meal_reversal.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_menu' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_menu` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_menu.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_service_plan' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_service_plan` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_service_plan.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_canteen_subsidy_rule' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_canteen_subsidy_rule` DROP COLUMN `company_id`', 'SELECT ''gad_canteen_subsidy_rule.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_contract' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_contract` DROP COLUMN `company_id`', 'SELECT ''gad_contract.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_contract_version' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_contract_version` DROP COLUMN `company_id`', 'SELECT ''gad_contract_version.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dict_type' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dict_type` DROP COLUMN `company_id`', 'SELECT ''gad_dict_type.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_direct_purchase_limit' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_direct_purchase_limit` DROP COLUMN `company_id`', 'SELECT ''gad_direct_purchase_limit.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_allocation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_allocation` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_allocation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_application' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_application` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_application.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_application_review' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_application_review` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_application_review.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_bed' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_bed` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_bed.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_bill' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_bill` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_bill.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_building' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_building` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_building.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_business_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_business_history` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_business_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_checkin_handover' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_checkin_handover` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_checkin_handover.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_checkout_application' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_checkout_application` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_checkout_application.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_common_area_usage' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_common_area_usage` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_common_area_usage.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_exception` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_expense_sync_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_expense_sync_log` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_expense_sync_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_facility' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_facility` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_facility.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_fee_rule' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_fee_rule` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_fee_rule.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_inspection' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_inspection` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_inspection.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_inspection_plan' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_inspection_plan` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_inspection_plan.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_maintenance' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_maintenance` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_maintenance.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_master_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_master_history` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_master_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_rectification' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_rectification` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_rectification.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_resident_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_resident_history` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_resident_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_room' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_room` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_room.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_statistics_snapshot' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_statistics_snapshot` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_statistics_snapshot.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_transfer' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_transfer` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_transfer.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_type' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_type` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_type.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_dormitory_visitor' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_dormitory_visitor` DROP COLUMN `company_id`', 'SELECT ''gad_dormitory_visitor.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_exception_action' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_exception_action` DROP COLUMN `company_id`', 'SELECT ''gad_exception_action.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense` DROP COLUMN `company_id`', 'SELECT ''gad_expense.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_adjustment' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_adjustment` DROP COLUMN `company_id`', 'SELECT ''gad_expense_adjustment.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_allocation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_allocation` DROP COLUMN `company_id`', 'SELECT ''gad_expense_allocation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_allocation_rule' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_allocation_rule` DROP COLUMN `company_id`', 'SELECT ''gad_expense_allocation_rule.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_budget' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_budget` DROP COLUMN `company_id`', 'SELECT ''gad_expense_budget.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_budget_adjustment' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_budget_adjustment` DROP COLUMN `company_id`', 'SELECT ''gad_expense_budget_adjustment.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_budget_period' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_budget_period` DROP COLUMN `company_id`', 'SELECT ''gad_expense_budget_period.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_budget_transaction' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_budget_transaction` DROP COLUMN `company_id`', 'SELECT ''gad_expense_budget_transaction.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_category` DROP COLUMN `company_id`', 'SELECT ''gad_expense_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_exception` DROP COLUMN `company_id`', 'SELECT ''gad_expense_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_file' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_file` DROP COLUMN `company_id`', 'SELECT ''gad_expense_file.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_finance_batch' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_finance_batch` DROP COLUMN `company_id`', 'SELECT ''gad_expense_finance_batch.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_policy' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_policy` DROP COLUMN `company_id`', 'SELECT ''gad_expense_policy.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_expense_reconciliation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_expense_reconciliation` DROP COLUMN `company_id`', 'SELECT ''gad_expense_reconciliation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_file_relation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_file_relation` DROP COLUMN `company_id`', 'SELECT ''gad_file_relation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_finance_sync_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_finance_sync_log` DROP COLUMN `company_id`', 'SELECT ''gad_finance_sync_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_forklift_operation_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_forklift_operation_record` DROP COLUMN `company_id`', 'SELECT ''gad_forklift_operation_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_idempotency' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_idempotency` DROP COLUMN `company_id`', 'SELECT ''gad_idempotency.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_idempotency_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_idempotency_record` DROP COLUMN `company_id`', 'SELECT ''gad_idempotency_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_invoice_register' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_invoice_register` DROP COLUMN `company_id`', 'SELECT ''gad_invoice_register.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_item` DROP COLUMN `company_id`', 'SELECT ''gad_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_item_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_item_category` DROP COLUMN `company_id`', 'SELECT ''gad_item_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_item_change_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_item_change_log` DROP COLUMN `company_id`', 'SELECT ''gad_item_change_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_item_quotation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_item_quotation` DROP COLUMN `company_id`', 'SELECT ''gad_item_quotation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_item_supplier' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_item_supplier` DROP COLUMN `company_id`', 'SELECT ''gad_item_supplier.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_lost_found_claim' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_lost_found_claim` DROP COLUMN `company_id`', 'SELECT ''gad_lost_found_claim.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_lost_found_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_lost_found_record` DROP COLUMN `company_id`', 'SELECT ''gad_lost_found_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_mail_handover' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_mail_handover` DROP COLUMN `company_id`', 'SELECT ''gad_mail_handover.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_mail_register' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_mail_register` DROP COLUMN `company_id`', 'SELECT ''gad_mail_register.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting` DROP COLUMN `company_id`', 'SELECT ''gad_meeting.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_application' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_application` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_application.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_arrangement' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_arrangement` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_arrangement.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_attendee' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_attendee` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_attendee.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_booking' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_booking` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_booking.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_exception` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_execution_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_execution_log` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_execution_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_expense' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_expense` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_expense.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_expense_sync_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_expense_sync_log` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_expense_sync_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_minutes' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_minutes` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_minutes.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_notification' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_notification` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_notification.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_resolution' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_resolution` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_resolution.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_review_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_review_history` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_review_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_room' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_room` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_room.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_room_calendar' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_room_calendar` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_room_calendar.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_room_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_room_category` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_room_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_room_resource' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_room_resource` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_room_resource.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_room_status_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_room_status_history` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_room_status_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_room_version' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_room_version` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_room_version.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_meeting_service_request' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_meeting_service_request` DROP COLUMN `company_id`', 'SELECT ''gad_meeting_service_request.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_month_close' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_month_close` DROP COLUMN `company_id`', 'SELECT ''gad_month_close.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_month_close_snapshot' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_month_close_snapshot` DROP COLUMN `company_id`', 'SELECT ''gad_month_close_snapshot.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_operation_audit' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_operation_audit` DROP COLUMN `company_id`', 'SELECT ''gad_operation_audit.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_execution' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_execution` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_execution.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_execution_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_execution_item` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_execution_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_order_link' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_order_link` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_order_link.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_request' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_request` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_request.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_request_change' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_request_change` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_request_change.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_task' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_task` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_task.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_task_assignee' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_task_assignee` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_task_assignee.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_task_change' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_task_change` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_task_change.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_purchase_task_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_purchase_task_item` DROP COLUMN `company_id`', 'SELECT ''gad_purchase_task_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_receipt' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_receipt` DROP COLUMN `company_id`', 'SELECT ''gad_receipt.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_reconciliation_diff' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_reconciliation_diff` DROP COLUMN `company_id`', 'SELECT ''gad_reconciliation_diff.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_access_audit' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_access_audit` DROP COLUMN `company_id`', 'SELECT ''gad_report_access_audit.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_category` DROP COLUMN `company_id`', 'SELECT ''gad_report_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_data_quality_check' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_data_quality_check` DROP COLUMN `company_id`', 'SELECT ''gad_report_data_quality_check.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_dataset' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_dataset` DROP COLUMN `company_id`', 'SELECT ''gad_report_dataset.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_definition' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_definition` DROP COLUMN `company_id`', 'SELECT ''gad_report_definition.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_export_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_export_log` DROP COLUMN `company_id`', 'SELECT ''gad_report_export_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_export_task' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_export_task` DROP COLUMN `company_id`', 'SELECT ''gad_report_export_task.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_group_summary_line' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_group_summary_line` DROP COLUMN `company_id`', 'SELECT ''gad_report_group_summary_line.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_metric' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_metric` DROP COLUMN `company_id`', 'SELECT ''gad_report_metric.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_permission' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_permission` DROP COLUMN `company_id`', 'SELECT ''gad_report_permission.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_query_profile' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_query_profile` DROP COLUMN `company_id`', 'SELECT ''gad_report_query_profile.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_run' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_run` DROP COLUMN `company_id`', 'SELECT ''gad_report_run.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_run_file' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_run_file` DROP COLUMN `company_id`', 'SELECT ''gad_report_run_file.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_schedule' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_schedule` DROP COLUMN `company_id`', 'SELECT ''gad_report_schedule.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_snapshot_batch' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_snapshot_batch` DROP COLUMN `company_id`', 'SELECT ''gad_report_snapshot_batch.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_snapshot_data' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_snapshot_data` DROP COLUMN `company_id`', 'SELECT ''gad_report_snapshot_data.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_subscription' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_subscription` DROP COLUMN `company_id`', 'SELECT ''gad_report_subscription.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_report_subscription_delivery' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_report_subscription_delivery` DROP COLUMN `company_id`', 'SELECT ''gad_report_subscription_delivery.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource` DROP COLUMN `company_id`', 'SELECT ''gad_resource.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_allocation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_allocation` DROP COLUMN `company_id`', 'SELECT ''gad_resource_allocation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_allocation_application' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_allocation_application` DROP COLUMN `company_id`', 'SELECT ''gad_resource_allocation_application.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_allocation_department' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_allocation_department` DROP COLUMN `company_id`', 'SELECT ''gad_resource_allocation_department.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_allocation_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_allocation_history` DROP COLUMN `company_id`', 'SELECT ''gad_resource_allocation_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_attribute_template' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_attribute_template` DROP COLUMN `company_id`', 'SELECT ''gad_resource_attribute_template.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_booking' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_booking` DROP COLUMN `company_id`', 'SELECT ''gad_resource_booking.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_category` DROP COLUMN `company_id`', 'SELECT ''gad_resource_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_category_rule' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_category_rule` DROP COLUMN `company_id`', 'SELECT ''gad_resource_category_rule.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_conversion' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_conversion` DROP COLUMN `company_id`', 'SELECT ''gad_resource_conversion.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_exception` DROP COLUMN `company_id`', 'SELECT ''gad_resource_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_export_task' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_export_task` DROP COLUMN `company_id`', 'SELECT ''gad_resource_export_task.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_handover' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_handover` DROP COLUMN `company_id`', 'SELECT ''gad_resource_handover.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_import_batch' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_import_batch` DROP COLUMN `company_id`', 'SELECT ''gad_resource_import_batch.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_inspection' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_inspection` DROP COLUMN `company_id`', 'SELECT ''gad_resource_inspection.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_loan' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_loan` DROP COLUMN `company_id`', 'SELECT ''gad_resource_loan.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_location_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_location_history` DROP COLUMN `company_id`', 'SELECT ''gad_resource_location_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_maintenance' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_maintenance` DROP COLUMN `company_id`', 'SELECT ''gad_resource_maintenance.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_ownership' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_ownership` DROP COLUMN `company_id`', 'SELECT ''gad_resource_ownership.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_query_profile' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_query_profile` DROP COLUMN `company_id`', 'SELECT ''gad_resource_query_profile.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_recovery' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_recovery` DROP COLUMN `company_id`', 'SELECT ''gad_resource_recovery.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_source' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_source` DROP COLUMN `company_id`', 'SELECT ''gad_resource_source.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_status_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_status_history` DROP COLUMN `company_id`', 'SELECT ''gad_resource_status_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_resource_version' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_resource_version` DROP COLUMN `company_id`', 'SELECT ''gad_resource_version.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_review_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_review_record` DROP COLUMN `company_id`', 'SELECT ''gad_review_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_seal' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_seal` DROP COLUMN `company_id`', 'SELECT ''gad_seal.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_seal_application' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_seal_application` DROP COLUMN `company_id`', 'SELECT ''gad_seal_application.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_seal_usage_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_seal_usage_record` DROP COLUMN `company_id`', 'SELECT ''gad_seal_usage_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_category` DROP COLUMN `company_id`', 'SELECT ''gad_service_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_config' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_config` DROP COLUMN `company_id`', 'SELECT ''gad_service_config.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_config_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_config_history` DROP COLUMN `company_id`', 'SELECT ''gad_service_config_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_evaluation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_evaluation` DROP COLUMN `company_id`', 'SELECT ''gad_service_evaluation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_handling_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_handling_record` DROP COLUMN `company_id`', 'SELECT ''gad_service_handling_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_item` DROP COLUMN `company_id`', 'SELECT ''gad_service_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_provider` DROP COLUMN `company_id`', 'SELECT ''gad_service_provider.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_request' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_service_request` DROP COLUMN `company_id`', 'SELECT ''gad_service_request.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_status_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_status_log` DROP COLUMN `company_id`', 'SELECT ''gad_status_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_balance' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_balance` DROP COLUMN `company_id`', 'SELECT ''gad_stock_balance.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_count' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_count` DROP COLUMN `company_id`', 'SELECT ''gad_stock_count.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_freeze' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_freeze` DROP COLUMN `company_id`', 'SELECT ''gad_stock_freeze.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_inbound' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_inbound` DROP COLUMN `company_id`', 'SELECT ''gad_stock_inbound.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_issue' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_issue` DROP COLUMN `company_id`', 'SELECT ''gad_stock_issue.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_period_close' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_period_close` DROP COLUMN `company_id`', 'SELECT ''gad_stock_period_close.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_period_snapshot' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_period_snapshot` DROP COLUMN `company_id`', 'SELECT ''gad_stock_period_snapshot.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_return' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_return` DROP COLUMN `company_id`', 'SELECT ''gad_stock_return.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_reversal' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_reversal` DROP COLUMN `company_id`', 'SELECT ''gad_stock_reversal.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_scrap' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_scrap` DROP COLUMN `company_id`', 'SELECT ''gad_stock_scrap.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_transaction' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_transaction` DROP COLUMN `company_id`', 'SELECT ''gad_stock_transaction.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_transfer' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_transfer` DROP COLUMN `company_id`', 'SELECT ''gad_stock_transfer.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_stock_warning' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_stock_warning` DROP COLUMN `company_id`', 'SELECT ''gad_stock_warning.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_accident' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_accident` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_accident.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_application' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_application` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_application.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_application_review' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_application_review` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_application_review.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_business_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_business_history` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_business_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_category` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_check_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_check_record` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_check_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_contract' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_contract` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_contract.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_dispatch' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_dispatch` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_dispatch.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_document' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_document` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_document.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_driver' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_driver` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_driver.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_driver_qualification' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_driver_qualification` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_driver_qualification.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_energy_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_energy_record` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_energy_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_exception` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_expense' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_expense` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_expense.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_expense_sync_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_expense_sync_log` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_expense_sync_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_inspection' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_inspection` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_inspection.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_insurance' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_insurance` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_insurance.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_maintenance' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_maintenance` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_maintenance.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_meter_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_meter_record` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_meter_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_status_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_status_history` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_status_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_task' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_task` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_task.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_trip' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_trip` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_trip.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_vehicle_violation' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_vehicle_violation` DROP COLUMN `company_id`', 'SELECT ''gad_vehicle_violation.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor` DROP COLUMN `company_id`', 'SELECT ''gad_visitor.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_access_event' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_access_event` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_access_event.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_appointment' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_appointment` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_appointment.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_appointment_guest' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_appointment_guest` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_appointment_guest.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_appointment_requirement' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_appointment_requirement` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_appointment_requirement.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_appointment_review' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_appointment_review` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_appointment_review.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_belonging' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_belonging` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_belonging.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_belonging_event' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_belonging_event` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_belonging_event.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_business_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_business_history` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_business_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_category' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_category` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_category.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_checkin' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_checkin` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_checkin.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_checkin_companion' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_checkin_companion` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_checkin_companion.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_checkout' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_checkout` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_checkout.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_checkout_check' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_checkout_check` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_checkout_check.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_data_access_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_data_access_log` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_data_access_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_exception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_exception` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_exception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_export_task' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_export_task` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_export_task.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_extension' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_extension` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_extension.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_identity' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_identity` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_identity.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_import_batch' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_import_batch` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_import_batch.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_import_line' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_import_line` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_import_line.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_merge_log' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_merge_log` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_merge_log.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_organization_contact' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_organization_contact` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_organization_contact.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_parking_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_parking_record` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_parking_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_pass' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_pass` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_pass.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_pass_history' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_pass_history` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_pass_history.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_pass_location' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_pass_location` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_pass_location.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_qualification' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_qualification` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_qualification.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_reception' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_reception` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_reception.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_reception_staff' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_reception_staff` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_reception_staff.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_restriction' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_restriction` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_restriction.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_restriction_review' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_restriction_review` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_restriction_review.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_visitor_vehicle' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `gad_visitor_vehicle` DROP COLUMN `company_id`', 'SELECT ''gad_visitor_vehicle.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment` DROP COLUMN `company_id`', 'SELECT ''md_equipment.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_calibration_record' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_calibration_record` DROP COLUMN `company_id`', 'SELECT ''md_equipment_calibration_record.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_inspection` DROP COLUMN `company_id`', 'SELECT ''md_equipment_inspection.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection_binding' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_inspection_binding` DROP COLUMN `company_id`', 'SELECT ''md_equipment_inspection_binding.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection_item' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_inspection_item` DROP COLUMN `company_id`', 'SELECT ''md_equipment_inspection_item.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_inspection_template' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_inspection_template` DROP COLUMN `company_id`', 'SELECT ''md_equipment_inspection_template.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_maintenance_task' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_maintenance_task` DROP COLUMN `company_id`', 'SELECT ''md_equipment_maintenance_task.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_repair' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_repair` DROP COLUMN `company_id`', 'SELECT ''md_equipment_repair.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @col_exists := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'md_equipment_repair_part' AND COLUMN_NAME = 'company_id');
SET @ddl := IF(@col_exists > 0, 'ALTER TABLE `md_equipment_repair_part` DROP COLUMN `company_id`', 'SELECT ''md_equipment_repair_part.company_id absent'' AS msg');
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;


-- ============ 5. 后置校验（只读） ============
-- 预期：gad_company_col_left=0、gad_table_count=355、view_company_col_left=0、
--       depreciation_gen_has_company=0、category_scope_key_left=0
SELECT 'gad_company_col_left' AS chk, COUNT(*) AS cnt
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND COLUMN_NAME = 'company_id'
    AND (TABLE_NAME LIKE 'gad\_%' OR TABLE_NAME LIKE 'asset\_%' OR TABLE_NAME LIKE 'md\_equipment%' OR TABLE_NAME LIKE 'eam\_%')
UNION ALL
SELECT 'gad_table_count', COUNT(*)
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE'
    AND (TABLE_NAME LIKE 'gad\_%' OR TABLE_NAME LIKE 'asset\_%' OR TABLE_NAME LIKE 'md\_equipment%' OR TABLE_NAME LIKE 'eam\_%')
UNION ALL
SELECT 'view_company_col_left', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'v_gad_purchase_ledger' AND COLUMN_NAME = 'company_id'
UNION ALL
SELECT 'view_col_count', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'v_gad_purchase_ledger'
UNION ALL
SELECT 'depreciation_gen_has_company', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND COLUMN_NAME = 'period_active_key'
    AND (GENERATION_EXPRESSION LIKE '%company_id%' OR GENERATION_EXPRESSION IS NULL)
UNION ALL
SELECT 'depreciation_gen_exists', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'asset_depreciation' AND COLUMN_NAME = 'period_active_key'
UNION ALL
SELECT 'category_scope_key_left', COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'gad_service_provider_category' AND COLUMN_NAME = 'scope_key'
UNION ALL
SELECT 'ledger_rows', COUNT(*) FROM v_gad_purchase_ledger;
