-- =====================================================================
-- 固定资产台账 V1.1 —— 取得方式（内购/外购/投入）
-- 适用：MySQL 8+ / 本项目 aerps（RuoYi + MyBatis-Plus）
--
-- 口径：
--   内购 DOMESTIC   = 国内采购
--   外购 OVERSEAS   = 国外采购
--   投入 CONTRIBUTED = 投资投入
--
-- 迁移策略：
--   1. asset_info 先加可空列，存量数据统一回填「内购」，再收紧为 NOT NULL；
--   2. 字典类型与字典数据使用 WHERE NOT EXISTS 守卫，可重复执行；
--   3. 不使用 DELIMITER/存储过程，便于任意客户端逐条执行。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. asset_info 新增取得方式列（可空，便于存量回填）
-- ---------------------------------------------------------------------
SET @col_exists := (SELECT COUNT(*)
                    FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_NAME = 'asset_info'
                      AND COLUMN_NAME = 'acquisition_type');

SET @ddl := IF(@col_exists = 0,
    'ALTER TABLE asset_info ADD COLUMN acquisition_type VARCHAR(20) NULL COMMENT ''取得方式：字典 erp_asset_source_type（内购/外购/投入）'' AFTER enable_date',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------
-- 2. 存量回填：历史资产按「内购」处理
-- ---------------------------------------------------------------------
UPDATE asset_info
SET acquisition_type = 'DOMESTIC'
WHERE acquisition_type IS NULL OR acquisition_type = '';

-- ---------------------------------------------------------------------
-- 3. 收紧为非空（仅当前仍可空时执行）
-- ---------------------------------------------------------------------
SET @is_nullable := (SELECT IS_NULLABLE
                     FROM information_schema.COLUMNS
                     WHERE TABLE_SCHEMA = DATABASE()
                       AND TABLE_NAME = 'asset_info'
                       AND COLUMN_NAME = 'acquisition_type');

SET @ddl := IF(@is_nullable = 'YES',
    'ALTER TABLE asset_info MODIFY COLUMN acquisition_type VARCHAR(20) NOT NULL COMMENT ''取得方式：字典 erp_asset_source_type（内购/外购/投入）''',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ---------------------------------------------------------------------
-- 4. 字典类型：资产取得方式
-- ---------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '资产取得方式', 'erp_asset_source_type', '0', 'admin', SYSDATE(), '资产管理'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'erp_asset_source_type');

-- ---------------------------------------------------------------------
-- 5. 字典数据：内购 / 外购 / 投入
-- ---------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 1, '内购', 'DOMESTIC', 'erp_asset_source_type', 'primary', 'Y', '0', 'admin', SYSDATE(), '国内采购'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_source_type' AND dict_value = 'DOMESTIC');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 2, '外购', 'OVERSEAS', 'erp_asset_source_type', 'success', 'N', '0', 'admin', SYSDATE(), '国外采购'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_source_type' AND dict_value = 'OVERSEAS');

INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT 3, '投入', 'CONTRIBUTED', 'erp_asset_source_type', 'warning', 'N', '0', 'admin', SYSDATE(), '投资投入'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'erp_asset_source_type' AND dict_value = 'CONTRIBUTED');
