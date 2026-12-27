-- =============================================================================
-- 20261218_site_v2_p5_orphan_inv_cleanup.sql
--
-- 工单   : BORY-12-0138 / 8.2-E-01 / 8.4-03 存量悬空库存余额清理（P5）
-- 执行库 : aerps（本地开发/审计镜像库，容器 mysql）
-- 类型   : 备份表 DDL + 按主键/快照主键 DELETE（零业务表结构变更）
-- 范围   : 2026-11-30 ~ 2026-12-02 冒烟夹具（WMS冒烟厂区 / 冒烟生产仓库 / SMOKE-INT-*）
--          产生的 7 组悬空 warehouse_site_id 及关联冒烟库存/销售发货单据，共 182 行 / 13 表：
--            inv_balance            18（on_hand_qty 合计 146）
--            inv_transaction        53
--            inv_reservation        16
--            inv_receipt            17 + inv_receipt_item  17
--            inv_issue              17 + inv_issue_item    28
--            inv_count               4 + inv_count_item     4
--            sales_delivery          1 + sales_delivery_line  1（DN-202611-00001，API 冒烟用）
--            sales_order             3 + sales_order_line     3（SO-202611-00001~00003，API 冒烟用）
-- 依据   : ISSUE-8.4-01 8.4-03 存量 50 行经 Q135 已清 32 行（Dec 3 冒烟族），
--          余 18 行均为更早冒烟夹具且站点 ID 9121/10151/10171/10177/10186/10195/10201
--          在 site 中从未存在（P0 已快照 bak_site_v2_p0_inv_balance_dangling 18 行、
--          bak_site_v2_p0_inv_transaction_dangling 53 行）；用户 2026-12-18 指示处理。
-- 备份   : bak_site_v2_p5_* 13 张表（首次执行固定快照；回滚按逆序 INSERT ... SELECT）
-- 保留   : sys_number_sequence 发号水位、物料/供应商等主数据、54 条真实余额与 5 条预占；
--          上游生产/采购/维修冒烟单据不属于本次 18 行范围，不在本脚本删除。
-- 幂等   : 备份 CREATE TABLE IF NOT EXISTS；DELETE 仅按备份表主键集合，重放删除 0 行
-- 前置   : 必须先执行 20261218_site_v2_p5_inv_txn_guard_disable.sql 移除不可变守卫
-- 回滚   : 依次按 inv_balance → inv_reservation → inv_count_item → inv_count →
--          inv_receipt_item → inv_receipt → inv_issue → inv_issue_item →
--          inv_transaction → sales_order_line → sales_order →
--          sales_delivery_line → sales_delivery 从 bak_site_v2_p5_* INSERT 回业务表
-- =============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 清理前快照备份（首次执行后不可变） ----------
CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_balance AS
SELECT b.* FROM inv_balance b
WHERE (b.warehouse_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.warehouse_site_id AND s.del_flag = '0'))
   OR (b.zone_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.zone_site_id AND s.del_flag = '0'))
   OR (b.location_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.location_site_id AND s.del_flag = '0'));

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_reservation AS
SELECT r.* FROM inv_reservation r
WHERE r.balance_id IN (SELECT id FROM bak_site_v2_p5_inv_balance)
   OR NOT EXISTS (SELECT 1 FROM site s WHERE s.id = r.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_transaction AS
SELECT t.* FROM inv_transaction t
WHERE t.balance_id IN (SELECT id FROM bak_site_v2_p5_inv_balance)
   OR NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_receipt AS
SELECT h.* FROM inv_receipt h
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = h.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_receipt_item AS
SELECT i.* FROM inv_receipt_item i
WHERE i.receipt_id IN (SELECT id FROM bak_site_v2_p5_inv_receipt);

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_issue AS
SELECT h.* FROM inv_issue h
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = h.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_issue_item AS
SELECT i.* FROM inv_issue_item i
WHERE i.issue_id IN (SELECT id FROM bak_site_v2_p5_inv_issue);

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_count AS
SELECT h.* FROM inv_count h
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = h.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_inv_count_item AS
SELECT i.* FROM inv_count_item i
WHERE i.count_id IN (SELECT id FROM bak_site_v2_p5_inv_count);

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_sales_delivery AS
SELECT d.* FROM sales_delivery d
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = d.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_sales_delivery_line AS
SELECT i.* FROM sales_delivery_line i
WHERE i.delivery_id IN (SELECT id FROM bak_site_v2_p5_sales_delivery);

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_sales_order AS
SELECT o.* FROM sales_order o
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = o.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p5_sales_order_line AS
SELECT i.* FROM sales_order_line i
WHERE i.order_id IN (SELECT id FROM bak_site_v2_p5_sales_order);

-- ---------- 2) 快照行数核对 ----------
SELECT 'bak_site_v2_p5_inv_balance' AS bak_table, COUNT(*) AS rows_cnt, 18 AS expect FROM bak_site_v2_p5_inv_balance
UNION ALL SELECT 'bak_site_v2_p5_inv_transaction', COUNT(*), 53 FROM bak_site_v2_p5_inv_transaction
UNION ALL SELECT 'bak_site_v2_p5_inv_reservation', COUNT(*), 16 FROM bak_site_v2_p5_inv_reservation
UNION ALL SELECT 'bak_site_v2_p5_inv_receipt', COUNT(*), 17 FROM bak_site_v2_p5_inv_receipt
UNION ALL SELECT 'bak_site_v2_p5_inv_receipt_item', COUNT(*), 17 FROM bak_site_v2_p5_inv_receipt_item
UNION ALL SELECT 'bak_site_v2_p5_inv_issue', COUNT(*), 17 FROM bak_site_v2_p5_inv_issue
UNION ALL SELECT 'bak_site_v2_p5_inv_issue_item', COUNT(*), 28 FROM bak_site_v2_p5_inv_issue_item
UNION ALL SELECT 'bak_site_v2_p5_inv_count', COUNT(*), 4 FROM bak_site_v2_p5_inv_count
UNION ALL SELECT 'bak_site_v2_p5_inv_count_item', COUNT(*), 4 FROM bak_site_v2_p5_inv_count_item
UNION ALL SELECT 'bak_site_v2_p5_sales_delivery', COUNT(*), 1 FROM bak_site_v2_p5_sales_delivery
UNION ALL SELECT 'bak_site_v2_p5_sales_delivery_line', COUNT(*), 1 FROM bak_site_v2_p5_sales_delivery_line
UNION ALL SELECT 'bak_site_v2_p5_sales_order', COUNT(*), 3 FROM bak_site_v2_p5_sales_order
UNION ALL SELECT 'bak_site_v2_p5_sales_order_line', COUNT(*), 3 FROM bak_site_v2_p5_sales_order_line;

-- ---------- 3) 单事务按主键清理（重放为 0 行，幂等） ----------
START TRANSACTION;

-- 清理前再次核对，防止备份后业务表已变化造成误删
SELECT 'pre_inv_balance' AS chk, COUNT(*) AS cnt, 18 AS expect
FROM inv_balance WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_balance);
SELECT 'pre_inv_transaction' AS chk, COUNT(*) AS cnt, 53 AS expect
FROM inv_transaction WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_transaction);
SELECT 'pre_inv_reservation' AS chk, COUNT(*) AS cnt, 16 AS expect
FROM inv_reservation WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_reservation);
SELECT 'pre_inv_receipt' AS chk, COUNT(*) AS cnt, 17 AS expect
FROM inv_receipt WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_receipt);
SELECT 'pre_inv_receipt_item' AS chk, COUNT(*) AS cnt, 17 AS expect
FROM inv_receipt_item WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_receipt_item);
SELECT 'pre_inv_issue' AS chk, COUNT(*) AS cnt, 17 AS expect
FROM inv_issue WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_issue);
SELECT 'pre_inv_issue_item' AS chk, COUNT(*) AS cnt, 28 AS expect
FROM inv_issue_item WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_issue_item);
SELECT 'pre_inv_count' AS chk, COUNT(*) AS cnt, 4 AS expect
FROM inv_count WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_count);
SELECT 'pre_inv_count_item' AS chk, COUNT(*) AS cnt, 4 AS expect
FROM inv_count_item WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_count_item);
SELECT 'pre_sales_delivery' AS chk, COUNT(*) AS cnt, 1 AS expect
FROM sales_delivery WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_delivery);
SELECT 'pre_sales_delivery_line' AS chk, COUNT(*) AS cnt, 1 AS expect
FROM sales_delivery_line WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_delivery_line);
SELECT 'pre_sales_order' AS chk, COUNT(*) AS cnt, 3 AS expect
FROM sales_order WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_order);
SELECT 'pre_sales_order_line' AS chk, COUNT(*) AS cnt, 3 AS expect
FROM sales_order_line WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_order_line);

-- 先子表后主表
DELETE FROM sales_delivery_line WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_delivery_line);
SELECT ROW_COUNT() AS deleted_sales_delivery_line, 1 AS expect;
DELETE FROM sales_delivery WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_delivery);
SELECT ROW_COUNT() AS deleted_sales_delivery, 1 AS expect;
DELETE FROM sales_order_line WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_order_line);
SELECT ROW_COUNT() AS deleted_sales_order_line, 3 AS expect;
DELETE FROM sales_order WHERE id IN (SELECT id FROM bak_site_v2_p5_sales_order);
SELECT ROW_COUNT() AS deleted_sales_order, 3 AS expect;

DELETE FROM inv_transaction WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_transaction);
SELECT ROW_COUNT() AS deleted_inv_transaction, 53 AS expect;
DELETE FROM inv_issue_item WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_issue_item);
SELECT ROW_COUNT() AS deleted_inv_issue_item, 28 AS expect;
DELETE FROM inv_issue WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_issue);
SELECT ROW_COUNT() AS deleted_inv_issue, 17 AS expect;
DELETE FROM inv_receipt_item WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_receipt_item);
SELECT ROW_COUNT() AS deleted_inv_receipt_item, 17 AS expect;
DELETE FROM inv_receipt WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_receipt);
SELECT ROW_COUNT() AS deleted_inv_receipt, 17 AS expect;
DELETE FROM inv_count_item WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_count_item);
SELECT ROW_COUNT() AS deleted_inv_count_item, 4 AS expect;
DELETE FROM inv_count WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_count);
SELECT ROW_COUNT() AS deleted_inv_count, 4 AS expect;
DELETE FROM inv_reservation WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_reservation);
SELECT ROW_COUNT() AS deleted_inv_reservation, 16 AS expect;
DELETE FROM inv_balance WHERE id IN (SELECT id FROM bak_site_v2_p5_inv_balance);
SELECT ROW_COUNT() AS deleted_inv_balance, 18 AS expect;

COMMIT;

-- ---------- 4) 清理后校验：悬空站点引用应全部为 0 ----------
SELECT 'inv_balance_dangling' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_balance b
WHERE (b.warehouse_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.warehouse_site_id AND s.del_flag = '0'))
   OR (b.zone_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.zone_site_id AND s.del_flag = '0'))
   OR (b.location_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.location_site_id AND s.del_flag = '0'));
SELECT 'inv_transaction_dangling' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_transaction t
WHERE (t.warehouse_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.warehouse_site_id AND s.del_flag = '0'))
   OR (t.zone_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.zone_site_id AND s.del_flag = '0'))
   OR (t.location_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.location_site_id AND s.del_flag = '0'));
SELECT 'inv_reservation_dangling' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_reservation r
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = r.warehouse_site_id AND s.del_flag = '0')
   OR NOT EXISTS (SELECT 1 FROM site s WHERE s.id = r.zone_site_id AND s.del_flag = '0')
   OR NOT EXISTS (SELECT 1 FROM site s WHERE s.id = r.location_site_id AND s.del_flag = '0');
SELECT 'inv_receipt_dangling' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_receipt h
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = h.warehouse_site_id AND s.del_flag = '0');
SELECT 'inv_issue_dangling' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_issue h
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = h.warehouse_site_id AND s.del_flag = '0');
SELECT 'inv_count_dangling' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_count h
WHERE NOT EXISTS (SELECT 1 FROM site s WHERE s.id = h.warehouse_site_id AND s.del_flag = '0');
SELECT 'inv_transaction_orphan_balance' AS chk, COUNT(*) AS dangling_rows, 0 AS expect
FROM inv_transaction t
LEFT JOIN inv_balance b ON b.id = t.balance_id
WHERE t.balance_id IS NOT NULL AND b.id IS NULL;
SELECT 'inv_balance_total' AS chk, COUNT(*) AS after_cnt, 18 AS removed
FROM inv_balance
UNION ALL SELECT 'inv_transaction_total', COUNT(*), 53 FROM inv_transaction
UNION ALL SELECT 'inv_reservation_total', COUNT(*), 16 FROM inv_reservation
UNION ALL SELECT 'inv_receipt_total', COUNT(*), 17 FROM inv_receipt
UNION ALL SELECT 'inv_issue_total', COUNT(*), 17 FROM inv_issue
UNION ALL SELECT 'inv_count_total', COUNT(*), 4 FROM inv_count
UNION ALL SELECT 'sales_order_total', COUNT(*), 3 FROM sales_order
UNION ALL SELECT 'sales_delivery_total', COUNT(*), 1 FROM sales_delivery;
