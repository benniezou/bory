-- 20261213_q042_purchase_reconcile_cover_index.sql
-- Q042 / BORY-12-0091 采购增长慢查询整改（可修部分）：对账链路覆盖索引。
-- 执行库：主库 mysql 容器（127.0.0.1:3306）内应用实际使用的 schema（仓库默认 aerps；
--         若部署以 DB_URL 覆盖为其它库，则在覆盖目标库执行）。
-- 原因：phase10 审计（out/10.9/12_slow_sql.tsv）Top1 语句 avg 1068.83ms /
--       SUM_ROWS_EXAMINED 959,869，与 bory-erp PurchaseReconcileMapper
--       selectMismatchSample/selectCohortBuckets 同形：purchase_order_item 全表驱动，
--       经 idx_po_item_id 回查 purchase_receipt_item 后，还要回聚集索引取
--       receipt_id / arrival_qty / qualified_qty（该表 57 列宽行，36.5 万行）。
--       建 (po_item_id, receipt_id, arrival_qty, qualified_qty) 覆盖索引后，
--       收货侧联查变为 index-only，消除 31 万+ 次回表取数。
-- 幂等说明：沿用 sql/equipment_v11/05 与 20261212_purchase_snapshot_backfill.sql 的
--       information_schema 守卫 + PREPARE 惯例（MySQL 不支持 ADD INDEX IF NOT EXISTS），
--       重放是空操作。
-- 既有索引处置：idx_po_item_id(po_item_id) 是新索引的最左前缀，逻辑冗余，但为避免
--       本脚本单次变更面过大，本期保留；观察一个发布周期后另行评审再 DROP（见回滚段注）。
-- 备份：InnoDB 二级索引 ADD INDEX 走 INPLACE（在线 DDL，不锁 DML），36.5 万行预计秒级；
--       执行前仍按 runbooks/maintenance-window.md 口径备份 purchase_receipt_item。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--           3) 经审批后执行；4) register-migration.sh 登记账本（sha256/回滚）。
-- 回滚：ALTER TABLE purchase_receipt_item DROP INDEX idx_ri_poitem_cover;
--       （注：未来若 DROP 了 idx_po_item_id，需先回滚该 DROP 再回滚本脚本。）
-- 保留与归档策略、分区评估不在本脚本范围：属业务/运维裁定项，草案见
--       runbooks/Q042_purchase_data_retention_archive_strategy.md。

-- 1) purchase_receipt_item：对账收货侧覆盖索引
SET @add_idx := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.statistics
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt_item'
                        AND index_name = 'idx_ri_poitem_cover'),
              'SELECT ''purchase_receipt_item.idx_ri_poitem_cover 已存在，跳过建索引'' AS skip_add_index',
              'ALTER TABLE `purchase_receipt_item` ADD INDEX `idx_ri_poitem_cover` (`po_item_id`,`receipt_id`,`arrival_qty`,`qualified_qty`)')
);
PREPARE st FROM @add_idx; EXECUTE st; DEALLOCATE PREPARE st;

-- 2) 只读后置校验：索引存在且列序正确。验收：rows_cnt = 4，列序与上文一致。
SELECT SEQ_IN_INDEX, COLUMN_NAME
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'purchase_receipt_item'
  AND INDEX_NAME = 'idx_ri_poitem_cover'
ORDER BY SEQ_IN_INDEX;

-- 3) 只读效果核验（可选，人工执行）：重放审计 Top1 语句的 EXPLAIN，
--    收货侧应出现 'Index lookup on ri using idx_ri_poitem_cover' 且无回表 Filter；
--    EXPLAIN SELECT p.id AS po_item_id, p.po_id, p.line_no, p.received_qty, p.line_status,
--           COALESCE(SUM(CASE WHEN r.id IS NOT NULL THEN ri.arrival_qty END), 0) AS receipt_sum
--    FROM purchase_order_item p
--    LEFT JOIN purchase_receipt_item ri ON ri.po_item_id = p.id
--    LEFT JOIN purchase_receipt r ON r.id = ri.receipt_id AND r.del_flag = '0'
--    GROUP BY p.id, p.po_id, p.line_no, p.received_qty, p.line_status
--    HAVING ABS(COALESCE(p.received_qty, 0) - COALESCE(SUM(CASE WHEN r.id IS NOT NULL THEN ri.arrival_qty END), 0)) > 0.000001
--    LIMIT 10;
