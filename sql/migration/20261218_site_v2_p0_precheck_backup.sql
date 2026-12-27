-- ============================================================================
-- 20261218_site_v2_p0_precheck_backup.sql
-- 地点基础档案 V2（五顶级领域）P0 前置：只读体检 + 迁移前备份 + 悬空引用快照
--
-- 背景（deploy/audit/phase8/out/8.2-E_site_review.md、8.4.3-location-management.md）：
--   * 2026-12-12 审计记录 5 个 site_id 引用列共 263 条悬空引用，涉及 37 个从未存在的 site_id；
--   * 2026-12-18 对 aerps 只读复查：inv_balance 18 行（8 组 warehouse/zone/location 三元组，
--     其中 16 行有结存，on_hand_qty 合计 146，涉及 6 个物料）、inv_transaction 53 行
--     （warehouse_site_id 指向不存在站点，历史流水）、os_material_issue_detail 0 行；
--   * 有结存的孤儿余额不能自动删除/置零（等同抹账），历史流水受不可变守卫保护，
--     处置方式（按映射补建站点 vs 清引用）须业务裁定，故本脚本只做三件事：
--       1) 备份迁移前地点主档三表与办公场所表；
--       2) 归档当前悬空引用行（供后续清理前核对与回滚）；
--       3) 输出悬空引用汇总与决策清单（只读）。
--   * 本脚本不含任何 DELETE / UPDATE 业务数据语句；业务确认后另出清理/补建脚本。
-- 幂等：CREATE TABLE IF NOT EXISTS；首次快照后重跑不会覆盖既有备份。
-- 回滚：仅在确认放弃备份时手工执行 DROP TABLE IF EXISTS bak_site_v2_p0_*;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 1) 迁移前主档备份（V2 改造基线快照）
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bak_site_v2_p0_site AS SELECT * FROM site;
CREATE TABLE IF NOT EXISTS bak_site_v2_p0_site_usage AS SELECT * FROM site_usage;
CREATE TABLE IF NOT EXISTS bak_site_v2_p0_site_change_log AS SELECT * FROM site_change_log;
CREATE TABLE IF NOT EXISTS bak_site_v2_p0_gad_office_site AS SELECT * FROM gad_office_site;

-- ---------------------------------------------------------------------------
-- 2) 当前悬空引用行归档（site 中不存在或非有效行）
--    判定口径：引用列非空且 site 中不存在同 id、del_flag='0' 的有效行
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bak_site_v2_p0_inv_balance_dangling AS
SELECT b.*
FROM inv_balance b
WHERE (b.warehouse_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.warehouse_site_id AND s.del_flag = '0'))
   OR (b.zone_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.zone_site_id AND s.del_flag = '0'))
   OR (b.location_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.location_site_id AND s.del_flag = '0'));

CREATE TABLE IF NOT EXISTS bak_site_v2_p0_inv_transaction_dangling AS
SELECT t.*
FROM inv_transaction t
WHERE t.warehouse_site_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.warehouse_site_id AND s.del_flag = '0');

CREATE TABLE IF NOT EXISTS bak_site_v2_p0_os_issue_detail_dangling AS
SELECT d.*
FROM os_material_issue_detail d
WHERE d.warehouse_site_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = d.warehouse_site_id AND s.del_flag = '0');

-- ---------------------------------------------------------------------------
-- 3) 只读体检：悬空引用汇总（全部 dangling_rows = 0 才满足 P0 清理通过）
-- ---------------------------------------------------------------------------
SELECT 'inv_balance' AS ref_table, COUNT(*) AS dangling_rows,
       COALESCE(SUM(b.on_hand_qty), 0) AS on_hand_qty,
       COALESCE(SUM(CASE WHEN b.on_hand_qty <> 0 THEN 1 ELSE 0 END), 0) AS non_zero_rows
FROM inv_balance b
WHERE (b.warehouse_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.warehouse_site_id AND s.del_flag = '0'))
   OR (b.zone_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.zone_site_id AND s.del_flag = '0'))
   OR (b.location_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.location_site_id AND s.del_flag = '0'));

SELECT 'inv_transaction' AS ref_table, COUNT(*) AS dangling_rows
FROM inv_transaction t
WHERE t.warehouse_site_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.warehouse_site_id AND s.del_flag = '0');

SELECT 'os_material_issue_detail' AS ref_table, COUNT(*) AS dangling_rows
FROM os_material_issue_detail d
WHERE d.warehouse_site_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = d.warehouse_site_id AND s.del_flag = '0');

-- 决策清单（一）：孤儿库存余额按三元组汇总，供业务确认「补建/映射到真实站点 vs 冲销」
-- 只查询不修数；结存非 0 的行禁止直接 DELETE。
SELECT b.warehouse_site_id, b.zone_site_id, b.location_site_id,
       COUNT(*) AS rows_cnt,
       SUM(b.on_hand_qty) AS on_hand_qty,
       SUM(b.reserved_qty) AS reserved_qty,
       SUM(b.frozen_qty) AS frozen_qty,
       COUNT(DISTINCT b.material_id) AS material_cnt,
       GROUP_CONCAT(DISTINCT b.material_code ORDER BY b.material_code SEPARATOR ',') AS material_codes
FROM inv_balance b
WHERE (b.warehouse_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.warehouse_site_id AND s.del_flag = '0'))
   OR (b.zone_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.zone_site_id AND s.del_flag = '0'))
   OR (b.location_site_id IS NOT NULL
       AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = b.location_site_id AND s.del_flag = '0'))
GROUP BY b.warehouse_site_id, b.zone_site_id, b.location_site_id
ORDER BY b.warehouse_site_id, b.zone_site_id, b.location_site_id;

-- 决策清单（二）：历史流水按不存在仓库汇总（只读，保留审计价值，不建议物理删除）
SELECT t.warehouse_site_id,
       COUNT(*) AS tx_cnt,
       MIN(t.tx_time) AS min_tx_time,
       MAX(t.tx_time) AS max_tx_time,
       COUNT(DISTINCT t.material_id) AS material_cnt
FROM inv_transaction t
WHERE t.warehouse_site_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM site s WHERE s.id = t.warehouse_site_id AND s.del_flag = '0')
GROUP BY t.warehouse_site_id
ORDER BY t.warehouse_site_id;

-- ---------------------------------------------------------------------------
-- 4) 快照结果确认
-- ---------------------------------------------------------------------------
SELECT 'bak_site_v2_p0_site' AS bak_table, COUNT(*) AS rows_cnt FROM bak_site_v2_p0_site
UNION ALL SELECT 'bak_site_v2_p0_site_usage', COUNT(*) FROM bak_site_v2_p0_site_usage
UNION ALL SELECT 'bak_site_v2_p0_site_change_log', COUNT(*) FROM bak_site_v2_p0_site_change_log
UNION ALL SELECT 'bak_site_v2_p0_gad_office_site', COUNT(*) FROM bak_site_v2_p0_gad_office_site
UNION ALL SELECT 'bak_site_v2_p0_inv_balance_dangling', COUNT(*) FROM bak_site_v2_p0_inv_balance_dangling
UNION ALL SELECT 'bak_site_v2_p0_inv_transaction_dangling', COUNT(*) FROM bak_site_v2_p0_inv_transaction_dangling
UNION ALL SELECT 'bak_site_v2_p0_os_issue_detail_dangling', COUNT(*) FROM bak_site_v2_p0_os_issue_detail_dangling;

-- ---------------------------------------------------------------------------
-- 回滚（仅在确认放弃备份时手工执行）：
-- DROP TABLE IF EXISTS bak_site_v2_p0_site;
-- DROP TABLE IF EXISTS bak_site_v2_p0_site_usage;
-- DROP TABLE IF EXISTS bak_site_v2_p0_site_change_log;
-- DROP TABLE IF EXISTS bak_site_v2_p0_gad_office_site;
-- DROP TABLE IF EXISTS bak_site_v2_p0_inv_balance_dangling;
-- DROP TABLE IF EXISTS bak_site_v2_p0_inv_transaction_dangling;
-- DROP TABLE IF EXISTS bak_site_v2_p0_os_issue_detail_dangling;
-- ---------------------------------------------------------------------------
