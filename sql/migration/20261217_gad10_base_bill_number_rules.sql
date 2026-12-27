-- ============================================================
-- GAD-10 行政费用管理 批次8A：补发号规则（费用单号、费用调整单号）
--   GAD_EXPENSE              行政费用单编号     GAD-EXPXXXXXX
--   GAD_EXPENSE_ADJUSTMENT   行政费用调整单号   GAD-EADJXXXXXX
--
-- 规则 ID 段：202612171600000092 - 202612171600000093
-- 号段 ID 段：202612171600000363 - 202612171600000366
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_EXPENSE', 'GAD_EXPENSE_ADJUSTMENT');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_EXPENSE', 'GAD_EXPENSE_ADJUSTMENT');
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
    SELECT 202612171600000092 AS id, 'GAD_EXPENSE' AS rule_code,
           '行政费用单编号' AS rule_name, 'GAD_EXPENSE' AS business_type,
           'GAD-EXPXXXXXX（GAD-10 行政费用单号，创建费用单时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000093, 'GAD_EXPENSE_ADJUSTMENT', '行政费用调整单编号',
           'GAD_EXPENSE_ADJUSTMENT', 'GAD-EADJXXXXXX（GAD-10 行政费用调整单号，创建调整单时发号，不回收）'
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
    SELECT 202612171600000363 AS id, 'GAD_EXPENSE' AS rule_code,
           'exp_prefix' AS segment_code, '行政费用单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-EXP' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-EXP' AS remark
    UNION ALL SELECT 202612171600000364, 'GAD_EXPENSE', 'exp_seq', '行政费用单号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000365, 'GAD_EXPENSE_ADJUSTMENT',
           'eadj_prefix', '行政费用调整单号前缀', 'FIXED', 'GAD-EADJ', 1, '固定前缀 GAD-EADJ'
    UNION ALL SELECT 202612171600000366, 'GAD_EXPENSE_ADJUSTMENT', 'eadj_seq',
           '行政费用调整单号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_EXPENSE', 'GAD_EXPENSE_ADJUSTMENT')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_EXPENSE', 'GAD_EXPENSE_ADJUSTMENT')) AS segments_added;
