-- 20261213_sys_number_sequence_backfill.sql
-- Q048 / BORY-12-0119：sys_number_sequence 计数器落后存量单号，创建下一单撞业务表唯一键（Duplicate entry 500）。
-- 执行库：aerps（生产库同构，逐库执行；脚本以 DATABASE() 为作用域，不写死库名）。
--
-- 背景（2026-12-13 aerps 只读实测，period_key=202612、sequence_key=GLOBAL）：
--   rule_code               counter  表内最大流水（业务表.单号列）                    落后
--   PRODUCTION_ORDER        31       41  production_order.mo_no           MO-202612-00041   10
--   WORK_REPORT              6       19  production_work_report.report_no RPT-202612-00019   13
--   MRP_SUGGESTION          37       47  mrp_purchase_suggestion.suggestion_no MRP-202612-00047 10
--   STOCK_ISSUE             11       14  inv_issue.issue_no               SI-202612-00014    3
--   STOCK_RECEIPT           15       20  inv_receipt.receipt_no           SR-202612-00020    5
--   STOCK_RESERVATION       10       15  inv_reservation.reservation_no   RSV-202612-00015   5
--   SUPPLIER                26       27  supplier.supplier_code           SUP-202612-00027   1
--   同期核对无落后（counter >= 表内最大）：MRP_PRODUCTION_SUGGESTION 10/10、MRP_PLAN 16/16、
--   MRP_RUN 35/35、PURCHASE_ORDER 17/15、PURCHASE_REQUISITION 6/6、PURCHASE_RECEIPT 9/9、
--   SALES_ORDER 2/NULL、FM_VOUCHER 1/1、PM_TASK 46/40、PROJECT 27/21、MOLD_USAGE 14/NULL、
--   OUTSOURCE_ORDER 8/8、CUSTOMER 5/5、MATERIAL 5/5。
-- 成因：迁移/导入/外部运行栈直接写入业务表（无 sys_number_log 发号记录），统一编码流水未同步；
--   BusinessNumberService.generate 走 INSERT..ON DUPLICATE KEY UPDATE current_value+step，
--   落在存量已占用区间即撞业务唯一键（如 uk_mo_no），HTTP 500 Duplicate entry。
--   代码侧已补取号前 ensureMinimum 自愈守卫（Q048），本脚本负责把存量计数器一次性对齐。
--
-- 方案：按各业务表「与 period_key 同周期的存量最大单号流水」GREATEST 回填 sys_number_sequence。
--   口径：流水 = SUBSTRING_INDEX(单号,'-',-1) 的数值；匹配 col LIKE '%-<period_key>-%'，
--   与 NumberSequenceAllocator 的周期键一致（MONTHLY=yyyyMM，DAILY=yyyyMMdd，NEVER=ALL 天然不匹配）。
--   只升不降（GREATEST），仅在实际落后时更新（WHERE EXISTS 落后判定），重放为全空操作——幂等。
--   覆盖该 rule_code 全部版本的序列行（按 rule_id 关联，逐 period_key 对齐），含逻辑删除行
--   （逻辑删除不释放唯一键，与 selectMaxMoSerial 口径一致）。
--
-- 执行前必须：
--   1) 备份目标表（本脚本仅写 sys_number_sequence；下列业务表为只读核对源）：
--      mysqldump --single-transaction aerps sys_number_sequence \
--        > backup/Q048_sys_number_sequence_$(date +%Y%m%d%H%M).sql
--      业务表（同构演练/核对用，可选）：production_order production_work_report
--        mrp_purchase_suggestion inv_issue inv_receipt inv_reservation supplier
--   2) DDL/DML 评审 + 生产执行前审批（runbooks/ddl-review-checklist.md）；
--   3) 执行后跑 scripts/register-migration.sh 登记账本（sha256/回滚）。
-- 回滚：从备份恢复 sys_number_sequence，或按上面「实测 counter」列逐行 UPDATE 回原值
--   （例：UPDATE sys_number_sequence s JOIN sys_number_rule r ON r.id=s.rule_id
--     AND r.rule_code='PRODUCTION_ORDER' AND s.sequence_key='GLOBAL' AND s.period_key='202612'
--     SET s.current_value=31;）。回填只升不降，回滚仅在确认无新单占用抬升后流水时执行。
-- 验证：文末只读 SELECT 输出 0 行即回填到位；有行即对应规则仍落后，排查后重跑对应段落。

-- ============================================================
-- 1) PRODUCTION_ORDER <- production_order.mo_no
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'PRODUCTION_ORDER'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(o.mo_no, '-', -1) AS UNSIGNED)), s.current_value))
    FROM production_order o WHERE o.mo_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM production_order o2
      WHERE o2.mo_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(o2.mo_no, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 2) WORK_REPORT <- production_work_report.report_no
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'WORK_REPORT'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(w.report_no, '-', -1) AS UNSIGNED)), s.current_value))
    FROM production_work_report w WHERE w.report_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM production_work_report w2
      WHERE w2.report_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(w2.report_no, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 3) MRP_SUGGESTION <- mrp_purchase_suggestion.suggestion_no
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'MRP_SUGGESTION'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(m.suggestion_no, '-', -1) AS UNSIGNED)), s.current_value))
    FROM mrp_purchase_suggestion m WHERE m.suggestion_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM mrp_purchase_suggestion m2
      WHERE m2.suggestion_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(m2.suggestion_no, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 4) STOCK_ISSUE <- inv_issue.issue_no
--    （当前库存单据仍走 legacy BusinessCodeService 发号；此处对齐防止切换到统一
--      编码服务后首单撞号，Q048 前提句「各业务表」口径）
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'STOCK_ISSUE'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(i.issue_no, '-', -1) AS UNSIGNED)), s.current_value))
    FROM inv_issue i WHERE i.issue_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM inv_issue i2
      WHERE i2.issue_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(i2.issue_no, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 5) STOCK_RECEIPT <- inv_receipt.receipt_no
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'STOCK_RECEIPT'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(rc.receipt_no, '-', -1) AS UNSIGNED)), s.current_value))
    FROM inv_receipt rc WHERE rc.receipt_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM inv_receipt rc2
      WHERE rc2.receipt_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(rc2.receipt_no, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 6) STOCK_RESERVATION <- inv_reservation.reservation_no
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'STOCK_RESERVATION'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(rv.reservation_no, '-', -1) AS UNSIGNED)), s.current_value))
    FROM inv_reservation rv WHERE rv.reservation_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM inv_reservation rv2
      WHERE rv2.reservation_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(rv2.reservation_no, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 7) SUPPLIER <- supplier.supplier_code
--    （仅匹配统一编码格式的 SUP-yyyyMM-* 行；历史手工码 W015 等天然不参与）
-- ============================================================
UPDATE sys_number_sequence s
JOIN sys_number_rule r ON r.id = s.rule_id AND r.rule_code = 'SUPPLIER'
SET s.current_value = (SELECT GREATEST(s.current_value,
        COALESCE(MAX(CAST(SUBSTRING_INDEX(sp.supplier_code, '-', -1) AS UNSIGNED)), s.current_value))
    FROM supplier sp WHERE sp.supplier_code COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')),
    s.version = s.version + 1
WHERE s.sequence_key = 'GLOBAL'
  AND EXISTS (SELECT 1 FROM supplier sp2
      WHERE sp2.supplier_code COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')
      HAVING MAX(CAST(SUBSTRING_INDEX(sp2.supplier_code, '-', -1) AS UNSIGNED)) > s.current_value);

-- ============================================================
-- 验证（只读）：应返回 0 行；有行即该规则序列仍落后，需人工排查后重跑对应段落
-- ============================================================
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(o.mo_no,'-',-1) AS UNSIGNED)) FROM production_order o
         WHERE o.mo_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) AS tbl_max
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'PRODUCTION_ORDER' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(o.mo_no,'-',-1) AS UNSIGNED)) FROM production_order o
        WHERE o.mo_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value
UNION ALL
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(w.report_no,'-',-1) AS UNSIGNED)) FROM production_work_report w
         WHERE w.report_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%'))
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'WORK_REPORT' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(w.report_no,'-',-1) AS UNSIGNED)) FROM production_work_report w
        WHERE w.report_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value
UNION ALL
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(m.suggestion_no,'-',-1) AS UNSIGNED)) FROM mrp_purchase_suggestion m
         WHERE m.suggestion_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%'))
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'MRP_SUGGESTION' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(m.suggestion_no,'-',-1) AS UNSIGNED)) FROM mrp_purchase_suggestion m
        WHERE m.suggestion_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value
UNION ALL
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(i.issue_no,'-',-1) AS UNSIGNED)) FROM inv_issue i
         WHERE i.issue_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%'))
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'STOCK_ISSUE' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(i.issue_no,'-',-1) AS UNSIGNED)) FROM inv_issue i
        WHERE i.issue_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value
UNION ALL
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(rc.receipt_no,'-',-1) AS UNSIGNED)) FROM inv_receipt rc
         WHERE rc.receipt_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%'))
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'STOCK_RECEIPT' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(rc.receipt_no,'-',-1) AS UNSIGNED)) FROM inv_receipt rc
        WHERE rc.receipt_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value
UNION ALL
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(rv.reservation_no,'-',-1) AS UNSIGNED)) FROM inv_reservation rv
         WHERE rv.reservation_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%'))
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'STOCK_RESERVATION' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(rv.reservation_no,'-',-1) AS UNSIGNED)) FROM inv_reservation rv
        WHERE rv.reservation_no COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value
UNION ALL
SELECT r.rule_code, s.period_key, s.current_value,
       (SELECT MAX(CAST(SUBSTRING_INDEX(sp.supplier_code,'-',-1) AS UNSIGNED)) FROM supplier sp
         WHERE sp.supplier_code COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%'))
FROM sys_number_sequence s JOIN sys_number_rule r ON r.id = s.rule_id
WHERE r.rule_code = 'SUPPLIER' AND s.sequence_key = 'GLOBAL'
  AND (SELECT MAX(CAST(SUBSTRING_INDEX(sp.supplier_code,'-',-1) AS UNSIGNED)) FROM supplier sp
        WHERE sp.supplier_code COLLATE utf8mb4_general_ci LIKE CONCAT('%-', s.period_key, '-%')) > s.current_value;
