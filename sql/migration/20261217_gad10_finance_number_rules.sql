-- ============================================================
-- GAD-10 行政费用管理 批次8C：补发号规则（财务交接批次号、财务对账编号、异常编号）
--   GAD_EXPENSE_FINANCE_BATCH      财务交接批次号   GAD-EFBXXXXXX
--   GAD_EXPENSE_RECONCILIATION     财务对账编号     GAD-ERCXXXXXX
--   GAD_EXPENSE_EXCEPTION          异常编号         GAD-EEXXXXXXX
--
-- 规则 ID 段：202612171600000098 - 202612171600000100
-- 号段 ID 段：202612171600000375 - 202612171600000380
-- 幂等：按 rule_code+id / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_EXPENSE_FINANCE_BATCH', 'GAD_EXPENSE_RECONCILIATION',
--                           'GAD_EXPENSE_EXCEPTION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_EXPENSE_FINANCE_BATCH', 'GAD_EXPENSE_RECONCILIATION',
--                         'GAD_EXPENSE_EXCEPTION');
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
    SELECT 202612171600000098 AS id, 'GAD_EXPENSE_FINANCE_BATCH' AS rule_code,
           '财务交接批次号' AS rule_name, 'GAD_EXPENSE_FINANCE_BATCH' AS business_type,
           'GAD-EFBXXXXXX（GAD-10 财务交接批次号，创建批次时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000099, 'GAD_EXPENSE_RECONCILIATION', '财务对账编号',
           'GAD_EXPENSE_RECONCILIATION', 'GAD-ERCXXXXXX（GAD-10 财务对账编号，创建对账时发号，不回收）'
    UNION ALL SELECT 202612171600000100, 'GAD_EXPENSE_EXCEPTION', '行政费用异常编号',
           'GAD_EXPENSE_EXCEPTION', 'GAD-EEXXXXXXX（GAD-10 行政费用异常编号，创建异常时发号，不回收）'
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code AND r.id = x.id
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612171600000375 AS id, 'GAD_EXPENSE_FINANCE_BATCH' AS rule_code,
           'efb_prefix' AS segment_code, '财务交接批次号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-EFB' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-EFB' AS remark
    UNION ALL SELECT 202612171600000376, 'GAD_EXPENSE_FINANCE_BATCH', 'efb_seq',
           '财务交接批次号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000377, 'GAD_EXPENSE_RECONCILIATION',
           'erc_prefix', '财务对账编号前缀', 'FIXED', 'GAD-ERC', 1, '固定前缀 GAD-ERC'
    UNION ALL SELECT 202612171600000378, 'GAD_EXPENSE_RECONCILIATION', 'erc_seq',
           '财务对账编号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000379, 'GAD_EXPENSE_EXCEPTION',
           'eex_prefix', '行政费用异常编号前缀', 'FIXED', 'GAD-EEX', 1, '固定前缀 GAD-EEX'
    UNION ALL SELECT 202612171600000380, 'GAD_EXPENSE_EXCEPTION', 'eex_seq',
           '行政费用异常编号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_EXPENSE_FINANCE_BATCH', 'GAD_EXPENSE_RECONCILIATION',
                             'GAD_EXPENSE_EXCEPTION'))
           AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_EXPENSE_FINANCE_BATCH', 'GAD_EXPENSE_RECONCILIATION',
                               'GAD_EXPENSE_EXCEPTION'))
           AS segments_added;
