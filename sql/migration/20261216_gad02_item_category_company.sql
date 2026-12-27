-- GAD-02.1.1 §11：行政物品分类树按公司维护（集团不统一下发）
-- batch-03 建表时漏了 company_id，表内无数据，直接补列并加公司维度索引。

SET @c := (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_category' AND column_name = 'company_id');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_category ADD COLUMN company_id bigint NOT NULL COMMENT ''所属公司ID'' AFTER id',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;

SET @c := (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'gad_item_category' AND index_name = 'idx_gad_item_category_company');
SET @s := IF(@c = 0,
    'ALTER TABLE gad_item_category ADD KEY idx_gad_item_category_company (company_id, parent_id, sort_order)',
    'SELECT 1');
PREPARE st FROM @s; EXECUTE st; DEALLOCATE PREPARE st;
