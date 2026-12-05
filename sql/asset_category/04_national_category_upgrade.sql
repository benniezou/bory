-- =====================================================================
-- 固定资产分类字典 V1.1 —— 切换为「国标细类 + 折旧率」体系
-- 适用：MySQL 8+ / 本项目 aerps
--
-- 背景：以《資產分類層級字典》Excel 为准，导入 510 条 5 级分类
--       （1级4 / 2级20 / 3级80 / 4级234 / 5级172），
--       并停用上一版 66 条 FA_* 自定义分类（不物理删除，历史快照保留）。
--
-- 执行顺序：
--   1. 本文件（结构 + 停用旧分类）
--   2. 后端 POST /asset/category/import-national（导入 510 条 + 折旧默认值）
--   3. 03_migrate_check.sql 校验
--
-- 幂等：列通过 information_schema 判存在后添加；停用语句可重复执行。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 分类表补国标编码
--    Excel「分类说明」列：1~3 级为国标 8~11 位码（A01010100），
--    4 级 119 条为空、5 级全为空（企业补充细类）。
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS bory_add_column_if_absent;
DELIMITER $$
CREATE PROCEDURE bory_add_column_if_absent(
    IN p_table VARCHAR(64),
    IN p_column VARCHAR(64),
    IN p_definition VARCHAR(1000)
)
BEGIN
    IF NOT EXISTS(SELECT 1
                  FROM information_schema.COLUMNS
                  WHERE TABLE_SCHEMA = DATABASE()
                    AND TABLE_NAME = p_table
                    AND COLUMN_NAME = p_column) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN `', p_column, '` ', p_definition);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

CALL bory_add_column_if_absent('asset_category', 'national_code',
    'VARCHAR(20) NULL COMMENT ''国标分类编码（Excel 分类说明列，企业补充细类为空）'' AFTER category_code');

-- ---------------------------------------------------------------------
-- 2. 分类折旧表补年折旧率
--    取自 Excel「年折旧率」列，小数形式（0.095 = 9.5%），
--    与 residual_rate（百分数形式 5.0000）刻意保持不同口径：
--    年折旧率 = (1 - 净残值率) / 最低折旧年限。
-- ---------------------------------------------------------------------
CALL bory_add_column_if_absent('asset_category_depreciation', 'annual_depreciation_rate',
    'DECIMAL(12,8) NULL COMMENT ''年折旧率（税法口径，小数形式，0.095=9.5%）'' AFTER residual_rate');

DROP PROCEDURE IF EXISTS bory_add_column_if_absent;

-- ---------------------------------------------------------------------
-- 3. 停用上一版 FA_* 自定义分类
--    按层级倒序执行，保证任意时刻「启用子级必有启用父级」。
--    不物理删除：asset_category 的唯一索引与资产分类快照都依赖该行。
-- ---------------------------------------------------------------------
UPDATE asset_category SET status = 0, update_time = NOW()
WHERE del_flag = '0' AND status = 1 AND category_code LIKE 'FA\_%' AND category_level = 3;

UPDATE asset_category SET status = 0, update_time = NOW()
WHERE del_flag = '0' AND status = 1 AND category_code LIKE 'FA\_%' AND category_level = 2;

UPDATE asset_category SET status = 0, update_time = NOW()
WHERE del_flag = '0' AND status = 1 AND category_code LIKE 'FA\_%' AND category_level = 1;

-- 执行后应返回：启用 0 条 / 停用 66 条
SELECT SUM(status = 1) AS enabled_cnt, SUM(status = 0) AS disabled_cnt
FROM asset_category
WHERE del_flag = '0' AND category_code LIKE 'FA\_%';
