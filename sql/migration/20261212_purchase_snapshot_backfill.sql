-- 20261212_purchase_snapshot_backfill.sql
-- 3.6-R02 历史追溯退化整改：采购订单/收货单固化供应商与物料编码、名称快照。
-- 背景：purchase_order/purchase_receipt 仅存 supplier_id，明细仅存 material_id，
--       查询期经 PurchaseInfoFiller/MaterialInfoFiller 回填；主数据软删后历史单据展示为空。
-- 方案：A 单据快照（评审推荐）。下单/收货时由服务端写入快照，查询回填只补空值，不再覆盖快照。
-- 幂等说明：加列全部按 information_schema 守卫（MySQL 不支持 ALTER TABLE ADD COLUMN IF NOT EXISTS，
--       沿用 sql/equipment_v11/05 的 PREPARE 惯例），重放是空操作；回填段只填 NULL 行，可重复执行。
-- 列型对齐（2026-12-13 aerps 只读实测 information_schema）：supplier.supplier_code varchar(32)、
--       supplier.supplier_name varchar(200)、material.material_code varchar(64)、
--       material.material_name varchar(128)，快照列与主档逐列同型；快照列一律 NULL 允许
--       （历史行主档物理缺失时保持 NULL，新单由服务端校验保证非空，见 PurchaseInfoFiller 快照防绕过校验）。
-- 回填口径：按 id 关联 supplier/material 主档，包含 del_flag='2' 的软删行；
--           仅填充空列，快照已存在的行不覆盖，可重复执行回填段。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--           3) 备份受影响四表（purchase_order / purchase_order_item / purchase_receipt /
--              purchase_receipt_item，见 runbooks/maintenance-window.md 备份口径）；
--           4) 经审批后执行；5) register-migration.sh 登记账本（sha256/回滚）。
-- 发布门禁（BORY-12-0139 / 8.3-01）：迁移未执行前不得发布 HEAD——实体已含 8 个快照持久化列，
--       MyBatis-Plus BaseMapper 全字段 insert 在缺列库上必报 1054 Unknown column。
-- 回滚（仅结构，快照数据随列删除；需与代码回滚配套，否则 HEAD 建单撞 1054 的反向是旧代码全字段
--       select 撞不到列名不受影响、insert 不带快照列）：
--   ALTER TABLE purchase_order_item DROP COLUMN material_name, DROP COLUMN material_code;
--   ALTER TABLE purchase_receipt_item DROP COLUMN material_name, DROP COLUMN material_code;
--   ALTER TABLE purchase_receipt DROP COLUMN supplier_name, DROP COLUMN supplier_code;
--   ALTER TABLE purchase_order DROP COLUMN supplier_name, DROP COLUMN supplier_code;

-- 1) purchase_order：供应商编码/名称快照
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order'
                        AND column_name = 'supplier_code'),
              'SELECT ''purchase_order.supplier_code 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_order` ADD COLUMN `supplier_code` varchar(32) DEFAULT NULL COMMENT ''供应商编码快照（保存时服务端写入，不随主档改名）'' AFTER `supplier_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order'
                        AND column_name = 'supplier_name'),
              'SELECT ''purchase_order.supplier_name 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_order` ADD COLUMN `supplier_name` varchar(200) DEFAULT NULL COMMENT ''供应商名称快照（保存时服务端写入）'' AFTER `supplier_code`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 2) purchase_order_item：物料编码/名称快照
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order_item'
                        AND column_name = 'material_code'),
              'SELECT ''purchase_order_item.material_code 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_order_item` ADD COLUMN `material_code` varchar(64) DEFAULT NULL COMMENT ''物料编码快照（保存时服务端写入）'' AFTER `material_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_order_item'
                        AND column_name = 'material_name'),
              'SELECT ''purchase_order_item.material_name 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_order_item` ADD COLUMN `material_name` varchar(128) DEFAULT NULL COMMENT ''物料名称快照（保存时服务端写入）'' AFTER `material_code`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 3) purchase_receipt：供应商编码/名称快照
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt'
                        AND column_name = 'supplier_code'),
              'SELECT ''purchase_receipt.supplier_code 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_receipt` ADD COLUMN `supplier_code` varchar(32) DEFAULT NULL COMMENT ''供应商编码快照（收货时服务端写入，不随主档改名）'' AFTER `supplier_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt'
                        AND column_name = 'supplier_name'),
              'SELECT ''purchase_receipt.supplier_name 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_receipt` ADD COLUMN `supplier_name` varchar(200) DEFAULT NULL COMMENT ''供应商名称快照（收货时服务端写入）'' AFTER `supplier_code`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 4) purchase_receipt_item：物料编码/名称快照
SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt_item'
                        AND column_name = 'material_code'),
              'SELECT ''purchase_receipt_item.material_code 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_receipt_item` ADD COLUMN `material_code` varchar(64) DEFAULT NULL COMMENT ''物料编码快照（收货时服务端写入）'' AFTER `material_id`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

SET @add_col := (
    SELECT IF(EXISTS(SELECT 1 FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'purchase_receipt_item'
                        AND column_name = 'material_name'),
              'SELECT ''purchase_receipt_item.material_name 已存在，跳过加列'' AS skip_add_column',
              'ALTER TABLE `purchase_receipt_item` ADD COLUMN `material_name` varchar(128) DEFAULT NULL COMMENT ''物料名称快照（收货时服务端写入）'' AFTER `material_code`')
);
PREPARE st FROM @add_col; EXECUTE st; DEALLOCATE PREPARE st;

-- 5) 历史回填：只填 NULL，绝不覆盖已固化快照；主档物理缺失的行保持 NULL
UPDATE `purchase_order` po
  JOIN `supplier` s ON s.`id` = po.`supplier_id`
   SET po.`supplier_code` = s.`supplier_code`,
       po.`supplier_name` = s.`supplier_name`
 WHERE po.`supplier_code` IS NULL
    OR po.`supplier_name` IS NULL;

UPDATE `purchase_order_item` i
  JOIN `material` m ON m.`id` = i.`material_id`
   SET i.`material_code` = m.`material_code`,
       i.`material_name` = m.`material_name`
 WHERE i.`material_code` IS NULL
    OR i.`material_name` IS NULL;

UPDATE `purchase_receipt` r
  JOIN `supplier` s ON s.`id` = r.`supplier_id`
   SET r.`supplier_code` = s.`supplier_code`,
       r.`supplier_name` = s.`supplier_name`
 WHERE r.`supplier_code` IS NULL
    OR r.`supplier_name` IS NULL;

UPDATE `purchase_receipt_item` i
  JOIN `material` m ON m.`id` = i.`material_id`
   SET i.`material_code` = m.`material_code`,
       i.`material_name` = m.`material_name`
 WHERE i.`material_code` IS NULL
    OR i.`material_name` IS NULL;

-- 校验：主档仍存在但快照为空的行应为 0（主档已物理不存在的历史行保持 NULL）
-- SELECT 'purchase_order' AS t, COUNT(*) FROM purchase_order po JOIN supplier s ON s.id = po.supplier_id
--  WHERE po.supplier_code IS NULL OR po.supplier_name IS NULL
-- UNION ALL SELECT 'purchase_order_item', COUNT(*) FROM purchase_order_item i JOIN material m ON m.id = i.material_id
--  WHERE i.material_code IS NULL OR i.material_name IS NULL
-- UNION ALL SELECT 'purchase_receipt', COUNT(*) FROM purchase_receipt r JOIN supplier s ON s.id = r.supplier_id
--  WHERE r.supplier_code IS NULL OR r.supplier_name IS NULL
-- UNION ALL SELECT 'purchase_receipt_item', COUNT(*) FROM purchase_receipt_item i JOIN material m ON m.id = i.material_id
--  WHERE i.material_code IS NULL OR i.material_name IS NULL;
