-- ============================================================
-- GAD-02 行政零星采购：补发号规则缺口（验收 / 领用出库 / 库存退库）
--
-- 背景：20261216_gad02_procurement_flow.sql 只种了 9 条 GAD 规则
--   （物品/请购/任务/执行/到货/入库/月结/对账差异/异常），
--   落地代码时另有三个单据需要独立单号：
--     · 验收单 `gad_acceptance.acceptance_no`      → GAD-AC-XXXXXX
--     · 领用单 `gad_stock_issue.issue_no`          → GAD-SO-XXXXXX
--     · 退库单 `gad_stock_return.return_no`        → GAD-SR-XXXXXX
--   此前领用/退库借用 GAD-SI（入库）号池，会和入库单号混发，故补本迁移。
--
-- 幂等：按 rule_code 判存在，重复执行只跳过；空库可直接跑。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id
--     WHERE r.rule_code IN ('GAD_ACCEPTANCE','GAD_STOCK_ISSUE','GAD_STOCK_RETURN');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_ACCEPTANCE','GAD_STOCK_ISSUE','GAD_STOCK_RETURN');
-- ============================================================

SET NAMES utf8mb4;

-- 1) 规则主表（形态与既有 GAD 规则一致：NEVER 重置、GLOBAL 流水、6 位序号、溢出 EXPAND）
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT x.id, x.rule_code, x.rule_name, x.business_type, 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, x.remark,
       'admin', NOW(), 'admin', NOW(), '0'
FROM (
    SELECT 202612161600000010 AS id, 'GAD_ACCEPTANCE' AS rule_code, 'GAD验收单号' AS rule_name,
           'GAD_ACCEPTANCE' AS business_type, 'GAD-AC-XXXXXX（02.1.6 采购验收）' AS remark
    UNION ALL SELECT 202612161600000011, 'GAD_STOCK_ISSUE', 'GAD领用出库单号', 'GAD_STOCK_ISSUE',
           'GAD-SO-XXXXXX（02.2.2 领用出库）'
    UNION ALL SELECT 202612161600000012, 'GAD_STOCK_RETURN', 'GAD库存退库单号', 'GAD_STOCK_RETURN',
           'GAD-SR-XXXXXX（02.2.3 库存退库）'
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code
);

-- 2) 号段：FIXED 前缀 + SEQUENCE（与 GAD-SI / GAD-RC 同构）
INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612161600000191 AS id, 'GAD_ACCEPTANCE' AS rule_code, 'ac_prefix' AS segment_code,
           '验收前缀' AS segment_name, 'FIXED' AS segment_type, 'GAD-AC' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-AC' AS remark
    UNION ALL SELECT 202612161600000192, 'GAD_ACCEPTANCE', 'ac_seq', '验收流水号', 'SEQUENCE', NULL, 2,
           '6 位顺序号'
    UNION ALL SELECT 202612161600000193, 'GAD_STOCK_ISSUE', 'so_prefix', '领用前缀', 'FIXED', 'GAD-SO', 1,
           '固定前缀 GAD-SO'
    UNION ALL SELECT 202612161600000194, 'GAD_STOCK_ISSUE', 'so_seq', '领用流水号', 'SEQUENCE', NULL, 2,
           '6 位顺序号'
    UNION ALL SELECT 202612161600000195, 'GAD_STOCK_RETURN', 'sr_prefix', '退库前缀', 'FIXED', 'GAD-SR', 1,
           '固定前缀 GAD-SR'
    UNION ALL SELECT 202612161600000196, 'GAD_STOCK_RETURN', 'sr_seq', '退库流水号', 'SEQUENCE', NULL, 2,
           '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

-- 3) 自校验：三条规则各两个号段（期望 3 / 6）
SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_ACCEPTANCE','GAD_STOCK_ISSUE','GAD_STOCK_RETURN')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_ACCEPTANCE','GAD_STOCK_ISSUE','GAD_STOCK_RETURN')) AS segments_added;
