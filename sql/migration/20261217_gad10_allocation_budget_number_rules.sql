-- ============================================================
-- GAD-10 行政费用管理 批次8B：补发号规则（费用分摊单号、预算编号、预算调整单号、预算流水编号）
--   GAD_EXPENSE_ALLOCATION           行政费用分摊单编号   GAD-EALXXXXXX
--   GAD_EXPENSE_BUDGET               行政费用预算编号     GAD-EBDXXXXXX
--   GAD_EXPENSE_BUDGET_ADJUSTMENT    预算调整单号         GAD-EBAXXXXXX
--   GAD_EXPENSE_BUDGET_TRANSACTION   预算流水编号         GAD-EBTXXXXXX
--
-- 规则 ID 段：202612171600000094 - 202612171600000097
-- 号段 ID 段：202612171600000367 - 202612171600000374
-- 幂等：按 rule_code+id / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_EXPENSE_ALLOCATION', 'GAD_EXPENSE_BUDGET',
--                           'GAD_EXPENSE_BUDGET_ADJUSTMENT', 'GAD_EXPENSE_BUDGET_TRANSACTION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_EXPENSE_ALLOCATION', 'GAD_EXPENSE_BUDGET',
--                         'GAD_EXPENSE_BUDGET_ADJUSTMENT', 'GAD_EXPENSE_BUDGET_TRANSACTION');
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
    SELECT 202612171600000094 AS id, 'GAD_EXPENSE_ALLOCATION' AS rule_code,
           '行政费用分摊单编号' AS rule_name, 'GAD_EXPENSE_ALLOCATION' AS business_type,
           'GAD-EALXXXXXX（GAD-10 行政费用分摊单号，创建分摊单时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000095, 'GAD_EXPENSE_BUDGET', '行政费用预算编号',
           'GAD_EXPENSE_BUDGET', 'GAD-EBDXXXXXX（GAD-10 行政费用预算编号，创建预算时发号，不回收）'
    UNION ALL SELECT 202612171600000096, 'GAD_EXPENSE_BUDGET_ADJUSTMENT', '预算调整单编号',
           'GAD_EXPENSE_BUDGET_ADJUSTMENT', 'GAD-EBAXXXXXX（GAD-10 预算调整单号，创建调整单时发号，不回收）'
    UNION ALL SELECT 202612171600000097, 'GAD_EXPENSE_BUDGET_TRANSACTION', '预算流水编号',
           'GAD_EXPENSE_BUDGET_TRANSACTION', 'GAD-EBTXXXXXX（GAD-10 预算流水编号，创建流水时发号，不回收）'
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
    SELECT 202612171600000367 AS id, 'GAD_EXPENSE_ALLOCATION' AS rule_code,
           'eal_prefix' AS segment_code, '行政费用分摊单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-EAL' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-EAL' AS remark
    UNION ALL SELECT 202612171600000368, 'GAD_EXPENSE_ALLOCATION', 'eal_seq',
           '行政费用分摊单号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000369, 'GAD_EXPENSE_BUDGET',
           'ebd_prefix', '行政费用预算编号前缀', 'FIXED', 'GAD-EBD', 1, '固定前缀 GAD-EBD'
    UNION ALL SELECT 202612171600000370, 'GAD_EXPENSE_BUDGET', 'ebd_seq',
           '行政费用预算编号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000371, 'GAD_EXPENSE_BUDGET_ADJUSTMENT',
           'eba_prefix', '预算调整单号前缀', 'FIXED', 'GAD-EBA', 1, '固定前缀 GAD-EBA'
    UNION ALL SELECT 202612171600000372, 'GAD_EXPENSE_BUDGET_ADJUSTMENT', 'eba_seq',
           '预算调整单号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000373, 'GAD_EXPENSE_BUDGET_TRANSACTION',
           'ebt_prefix', '预算流水编号前缀', 'FIXED', 'GAD-EBT', 1, '固定前缀 GAD-EBT'
    UNION ALL SELECT 202612171600000374, 'GAD_EXPENSE_BUDGET_TRANSACTION', 'ebt_seq',
           '预算流水编号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_EXPENSE_ALLOCATION', 'GAD_EXPENSE_BUDGET',
                             'GAD_EXPENSE_BUDGET_ADJUSTMENT', 'GAD_EXPENSE_BUDGET_TRANSACTION'))
           AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_EXPENSE_ALLOCATION', 'GAD_EXPENSE_BUDGET',
                               'GAD_EXPENSE_BUDGET_ADJUSTMENT', 'GAD_EXPENSE_BUDGET_TRANSACTION'))
           AS segments_added;
