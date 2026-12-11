-- 20261212_purchase_snapshot_backfill.sql
-- 3.6-R02 历史追溯退化整改：采购订单/收货单固化供应商与物料编码、名称快照。
-- 背景：purchase_order/purchase_receipt 仅存 supplier_id，明细仅存 material_id，
--       查询期经 PurchaseInfoFiller/MaterialInfoFiller 回填；主数据软删后历史单据展示为空。
-- 方案：A 单据快照（评审推荐）。下单/收货时由服务端写入快照，查询回填只补空值，不再覆盖快照。
-- 回填口径：按 id 关联 supplier/material 主档，包含 del_flag='2' 的软删行；
--           仅填充空列，快照已存在的行不覆盖，可重复执行回填段。
-- 执行前必须：1) DDL 评审（runbooks/ddl-review-checklist.md）；2) 隔离实例演练；
--           3) 经审批后执行；4) register-migration.sh 登记账本。
-- 回滚（仅结构，快照数据随列删除）：
--   ALTER TABLE purchase_order_item DROP COLUMN material_name, DROP COLUMN material_code;
--   ALTER TABLE purchase_receipt_item DROP COLUMN material_name, DROP COLUMN material_code;
--   ALTER TABLE purchase_receipt DROP COLUMN supplier_name, DROP COLUMN supplier_code;
--   ALTER TABLE purchase_order DROP COLUMN supplier_name, DROP COLUMN supplier_code;

ALTER TABLE `purchase_order`
  ADD COLUMN `supplier_code` varchar(32) DEFAULT NULL COMMENT '供应商编码快照（保存时服务端写入，不随主档改名）' AFTER `supplier_id`,
  ADD COLUMN `supplier_name` varchar(200) DEFAULT NULL COMMENT '供应商名称快照（保存时服务端写入）' AFTER `supplier_code`;

ALTER TABLE `purchase_order_item`
  ADD COLUMN `material_code` varchar(64) DEFAULT NULL COMMENT '物料编码快照（保存时服务端写入）' AFTER `material_id`,
  ADD COLUMN `material_name` varchar(128) DEFAULT NULL COMMENT '物料名称快照（保存时服务端写入）' AFTER `material_code`;

ALTER TABLE `purchase_receipt`
  ADD COLUMN `supplier_code` varchar(32) DEFAULT NULL COMMENT '供应商编码快照（收货时服务端写入，不随主档改名）' AFTER `supplier_id`,
  ADD COLUMN `supplier_name` varchar(200) DEFAULT NULL COMMENT '供应商名称快照（收货时服务端写入）' AFTER `supplier_code`;

ALTER TABLE `purchase_receipt_item`
  ADD COLUMN `material_code` varchar(64) DEFAULT NULL COMMENT '物料编码快照（收货时服务端写入）' AFTER `material_id`,
  ADD COLUMN `material_name` varchar(128) DEFAULT NULL COMMENT '物料名称快照（收货时服务端写入）' AFTER `material_code`;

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
