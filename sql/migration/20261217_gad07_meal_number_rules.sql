-- ============================================================
-- GAD-07 员工餐厅 批次7B：补发号规则（就餐记录、冲销记录、导入批次编号）
--   GAD_CANTEEN_MEAL_RECORD    员工就餐记录编号   GAD-CMRXXXXXX
--   GAD_CANTEEN_MEAL_REVERSAL  员工就餐冲销记录编号 GAD-CRVXXXXXX
--   GAD_CANTEEN_MEAL_IMPORT    员工就餐导入批次编号 GAD-CIBXXXXXX
--
-- 规则 ID 段：202612171600000088 - 202612171600000090
-- 号段 ID 段：202612171600000355 - 202612171600000360
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_CANTEEN_MEAL_RECORD', 'GAD_CANTEEN_MEAL_REVERSAL', 'GAD_CANTEEN_MEAL_IMPORT');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_CANTEEN_MEAL_RECORD', 'GAD_CANTEEN_MEAL_REVERSAL', 'GAD_CANTEEN_MEAL_IMPORT');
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
    SELECT 202612171600000088 AS id, 'GAD_CANTEEN_MEAL_RECORD' AS rule_code,
           '员工就餐记录编号' AS rule_name, 'GAD_CANTEEN_MEAL_RECORD' AS business_type,
           'GAD-CMRXXXXXX（GAD-07 就餐记录编号，创建就餐记录时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000089, 'GAD_CANTEEN_MEAL_REVERSAL',
           '员工就餐冲销记录编号', 'GAD_CANTEEN_MEAL_REVERSAL',
           'GAD-CRVXXXXXX（GAD-07 就餐冲销编号，创建冲销记录时发号，不回收）'
    UNION ALL SELECT 202612171600000090, 'GAD_CANTEEN_MEAL_IMPORT',
           '员工就餐导入批次编号', 'GAD_CANTEEN_MEAL_IMPORT',
           'GAD-CIBXXXXXX（GAD-07 就餐导入批次编号，创建导入批次时发号，不回收）'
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
    SELECT 202612171600000355 AS id, 'GAD_CANTEEN_MEAL_RECORD' AS rule_code,
           'cmr_prefix' AS segment_code, '就餐记录编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-CMR' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-CMR' AS remark
    UNION ALL SELECT 202612171600000356, 'GAD_CANTEEN_MEAL_RECORD', 'cmr_seq', '就餐记录编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000357, 'GAD_CANTEEN_MEAL_REVERSAL', 'crv_prefix', '就餐冲销编号前缀',
           'FIXED', 'GAD-CRV', 1, '固定前缀 GAD-CRV'
    UNION ALL SELECT 202612171600000358, 'GAD_CANTEEN_MEAL_REVERSAL', 'crv_seq', '就餐冲销编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000359, 'GAD_CANTEEN_MEAL_IMPORT', 'cib_prefix', '导入批次编号前缀',
           'FIXED', 'GAD-CIB', 1, '固定前缀 GAD-CIB'
    UNION ALL SELECT 202612171600000360, 'GAD_CANTEEN_MEAL_IMPORT', 'cib_seq', '导入批次编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_CANTEEN_MEAL_RECORD', 'GAD_CANTEEN_MEAL_REVERSAL', 'GAD_CANTEEN_MEAL_IMPORT')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_CANTEEN_MEAL_RECORD', 'GAD_CANTEEN_MEAL_REVERSAL', 'GAD_CANTEEN_MEAL_IMPORT')) AS segments_added;
