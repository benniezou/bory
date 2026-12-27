-- ============================================================
-- GAD-02 行政零星采购：补库存流水发号规则（gad_stock_transaction.transaction_no）
--
-- 背景：领用出库/退库过账时，每张单据的每行都写一条库存流水，流水号与单号
--   必须分池，否则同一号池会同时出现「单据」和「流水」两种语义的编号。
--   20261216_gad02_number_rules_gap.sql 只补了单据号（GAD-SO / GAD-SR），
--   本迁移补流水号池 GAD-TX。
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id
--     WHERE r.rule_code = 'GAD_STOCK_TRANSACTION';
--   DELETE FROM sys_number_rule WHERE rule_code = 'GAD_STOCK_TRANSACTION';
-- ============================================================

SET NAMES utf8mb4;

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
    SELECT 202612161600000013 AS id, 'GAD_STOCK_TRANSACTION' AS rule_code,
           'GAD库存流水号' AS rule_name, 'GAD_STOCK_TRANSACTION' AS business_type,
           'GAD-TX-XXXXXX（02.2.2/02.2.3 库存流水）' AS remark
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612161600000197 AS id, 'GAD_STOCK_TRANSACTION' AS rule_code,
           'tx_prefix' AS segment_code, '库存流水前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-TX' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-TX' AS remark
    UNION ALL SELECT 202612161600000198, 'GAD_STOCK_TRANSACTION', 'tx_seq', '库存流水号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code = 'GAD_STOCK_TRANSACTION') AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code = 'GAD_STOCK_TRANSACTION') AS segments_added;
