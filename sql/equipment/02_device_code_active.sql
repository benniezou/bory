-- =============================================================================
-- 设备编号唯一性：逻辑删除后可复用
-- 背景：eqp_device 采用 del_flag 逻辑删除，若唯一键只含 device_code，
--       删除后的档案会永久占用编号，导致同一资产删除后无法重新引入（编号=财产编号）。
-- 方案（与 asset_equipment_info.uk_equip_code_active 同口径）：
--       增加生成列 active_flag：del_flag='0' 时取 1，否则 NULL；
--       唯一键改为 (device_code, active_flag)——MySQL 唯一索引允许多个 NULL，
--       因此已删除行不参与唯一性约束，活跃行的编号仍保持全库唯一。
-- 幂等：可重复执行。
-- =============================================================================

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'eqp_device' AND column_name = 'active_flag') = 0,
    'ALTER TABLE eqp_device ADD COLUMN active_flag TINYINT GENERATED ALWAYS AS (IF(del_flag = ''0'', 1, NULL)) VIRTUAL COMMENT ''有效记录标记（逻辑删除后为NULL，供唯一键忽略已删行）''',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = 'eqp_device' AND index_name = 'uk_device_code') > 0,
    'ALTER TABLE eqp_device DROP INDEX uk_device_code',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = 'eqp_device' AND index_name = 'uk_device_code_active') = 0,
    'ALTER TABLE eqp_device ADD UNIQUE KEY uk_device_code_active (device_code, active_flag)',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 资产维度防重：同一资产最多一条“独立资产”设备行。
-- 不能用 (asset_id, is_independent_asset, active_flag)：附属子设备共享 asset_id 且 is_independent_asset 恒为 0，
-- 会被误判为重复；改用生成列，仅对“独立资产 + 活跃”的行赋值，其余行为 NULL 不参与唯一性。
SET @ddl = IF((SELECT COUNT(*) FROM information_schema.columns
               WHERE table_schema = DATABASE() AND table_name = 'eqp_device' AND column_name = 'independent_asset_key') = 0,
    'ALTER TABLE eqp_device ADD COLUMN independent_asset_key BIGINT GENERATED ALWAYS AS (IF(is_independent_asset = 1 AND del_flag = ''0'', asset_id, NULL)) VIRTUAL COMMENT ''独立资产设备唯一键（附属子设备为NULL）''',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @ddl = IF((SELECT COUNT(*) FROM information_schema.statistics
               WHERE table_schema = DATABASE() AND table_name = 'eqp_device' AND index_name = 'uk_asset_independent_active') = 0,
    'ALTER TABLE eqp_device ADD UNIQUE KEY uk_asset_independent_active (independent_asset_key)',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
