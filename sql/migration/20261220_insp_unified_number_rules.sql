-- 20261220_insp_unified_number_rules.sql
-- 统一巡检与设备保养引擎（35 表）编号规则种子：7 条规则，全部由现有编号引擎自动发号。
-- 规则：
--   1) INSP_ITEM_CODE: II+yyyyMMdd+4位日流水（如 II202612200001）
--   2) INSP_PLAN_CODE: IP+yyyyMMdd+4位日流水（如 IP202612200001）
--   3) INSP_TASK_CODE: IT+yyyyMMdd+5位日流水（如 IT2026122000001）
--   4) INSP_RECTIFICATION_CODE: IR+yyyyMMdd+4位日流水（如 IR202612200001）
--   5) EAM_MAINTENANCE_STANDARD_CODE: MS+yyyyMM+4位月流水（如 MS2026120001）
--   6) EAM_MAINTENANCE_PLAN_CODE: MP+yyyyMMdd+4位日流水（如 MP202612200001）
--   7) EAM_MAINTENANCE_TASK_CODE: PM+yyyyMM+5位月流水（如 PM20261200001）
-- 幂等：rule_code / (rule_id, segment_code) NOT EXISTS 守卫；重复执行不产生重复行。
-- 回滚：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id
--     WHERE r.rule_code IN ('INSP_ITEM_CODE','INSP_PLAN_CODE','INSP_TASK_CODE','INSP_RECTIFICATION_CODE',
--       'EAM_MAINTENANCE_STANDARD_CODE','EAM_MAINTENANCE_PLAN_CODE','EAM_MAINTENANCE_TASK_CODE');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('INSP_ITEM_CODE','INSP_PLAN_CODE','INSP_TASK_CODE',
--     'INSP_RECTIFICATION_CODE','EAM_MAINTENANCE_STANDARD_CODE','EAM_MAINTENANCE_PLAN_CODE','EAM_MAINTENANCE_TASK_CODE');
SET NAMES utf8mb4;

-- ============ 1) INSP_ITEM_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000101, 'INSP_ITEM_CODE', '巡检项目编码', 'INSP_ITEM_CODE', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'II+yyyyMMdd+4位日流水（如 II202612200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'INSP_ITEM_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001011 AS id, 'INSP_ITEM_CODE' AS rule_code, 'prefix' AS segment_code, '巡检项目编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'II' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 II' AS remark
    UNION ALL
    SELECT 202612202300001012, 'INSP_ITEM_CODE', 'date', '巡检项目编码日期', 'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612202300001013, 'INSP_ITEM_CODE', 'seq', '巡检项目编码日流水', 'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 2) INSP_PLAN_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000102, 'INSP_PLAN_CODE', '巡检计划编码', 'INSP_PLAN_CODE', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'IP+yyyyMMdd+4位日流水（如 IP202612200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'INSP_PLAN_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001021 AS id, 'INSP_PLAN_CODE' AS rule_code, 'prefix' AS segment_code, '巡检计划编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'IP' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 IP' AS remark
    UNION ALL
    SELECT 202612202300001022, 'INSP_PLAN_CODE', 'date', '巡检计划编码日期', 'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612202300001023, 'INSP_PLAN_CODE', 'seq', '巡检计划编码日流水', 'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 3) INSP_TASK_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000103, 'INSP_TASK_CODE', '巡检任务编码', 'INSP_TASK_CODE', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 5,
       NULL, 'EXPAND', NULL, NULL, 1, 'IT+yyyyMMdd+5位日流水（如 IT2026122000001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'INSP_TASK_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001031 AS id, 'INSP_TASK_CODE' AS rule_code, 'prefix' AS segment_code, '巡检任务编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'IT' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 IT' AS remark
    UNION ALL
    SELECT 202612202300001032, 'INSP_TASK_CODE', 'date', '巡检任务编码日期', 'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612202300001033, 'INSP_TASK_CODE', 'seq', '巡检任务编码日流水', 'SEQUENCE', NULL, NULL, 3, '5 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 4) INSP_RECTIFICATION_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000104, 'INSP_RECTIFICATION_CODE', '巡检整改编码', 'INSP_RECTIFICATION_CODE', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'IR+yyyyMMdd+4位日流水（如 IR202612200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'INSP_RECTIFICATION_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001041 AS id, 'INSP_RECTIFICATION_CODE' AS rule_code, 'prefix' AS segment_code, '巡检整改编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'IR' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 IR' AS remark
    UNION ALL
    SELECT 202612202300001042, 'INSP_RECTIFICATION_CODE', 'date', '巡检整改编码日期', 'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612202300001043, 'INSP_RECTIFICATION_CODE', 'seq', '巡检整改编码日流水', 'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 5) EAM_MAINTENANCE_STANDARD_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000105, 'EAM_MAINTENANCE_STANDARD_CODE', '保养标准编码', 'EAM_MAINTENANCE_STANDARD_CODE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'MS+yyyyMM+4位月流水（如 MS2026120001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'EAM_MAINTENANCE_STANDARD_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001051 AS id, 'EAM_MAINTENANCE_STANDARD_CODE' AS rule_code, 'prefix' AS segment_code, '保养标准编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'MS' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 MS' AS remark
    UNION ALL
    SELECT 202612202300001052, 'EAM_MAINTENANCE_STANDARD_CODE', 'date', '保养标准编码日期', 'DATE', NULL, 'yyyyMM', 2, '日期 yyyyMM'
    UNION ALL
    SELECT 202612202300001053, 'EAM_MAINTENANCE_STANDARD_CODE', 'seq', '保养标准编码月流水', 'SEQUENCE', NULL, NULL, 3, '4 位月流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 6) EAM_MAINTENANCE_PLAN_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000106, 'EAM_MAINTENANCE_PLAN_CODE', '保养计划编码', 'EAM_MAINTENANCE_PLAN_CODE', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'MP+yyyyMMdd+4位日流水（如 MP202612200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'EAM_MAINTENANCE_PLAN_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001061 AS id, 'EAM_MAINTENANCE_PLAN_CODE' AS rule_code, 'prefix' AS segment_code, '保养计划编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'MP' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 MP' AS remark
    UNION ALL
    SELECT 202612202300001062, 'EAM_MAINTENANCE_PLAN_CODE', 'date', '保养计划编码日期', 'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612202300001063, 'EAM_MAINTENANCE_PLAN_CODE', 'seq', '保养计划编码日流水', 'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 7) EAM_MAINTENANCE_TASK_CODE ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202300000107, 'EAM_MAINTENANCE_TASK_CODE', '保养工单编码', 'EAM_MAINTENANCE_TASK_CODE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 5,
       NULL, 'EXPAND', NULL, NULL, 1, 'PM+yyyyMM+5位月流水（如 PM20261200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'EAM_MAINTENANCE_TASK_CODE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202300001071 AS id, 'EAM_MAINTENANCE_TASK_CODE' AS rule_code, 'prefix' AS segment_code, '保养工单编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'PM' AS segment_value, NULL AS format_pattern, 1 AS segment_order,
           '固定前缀 PM' AS remark
    UNION ALL
    SELECT 202612202300001072, 'EAM_MAINTENANCE_TASK_CODE', 'date', '保养工单编码日期', 'DATE', NULL, 'yyyyMM', 2, '日期 yyyyMM'
    UNION ALL
    SELECT 202612202300001073, 'EAM_MAINTENANCE_TASK_CODE', 'seq', '保养工单编码月流水', 'SEQUENCE', NULL, NULL, 3, '5 位月流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ============ 后置校验（只读） ============
SELECT r.rule_code, r.rule_name, r.reset_type, r.sequence_length, COUNT(s.id) AS segment_cnt
FROM sys_number_rule r
LEFT JOIN sys_number_rule_segment s ON s.rule_id = r.id AND s.enabled = 1
WHERE r.rule_code IN ('INSP_ITEM_CODE','INSP_PLAN_CODE','INSP_TASK_CODE','INSP_RECTIFICATION_CODE',
  'EAM_MAINTENANCE_STANDARD_CODE','EAM_MAINTENANCE_PLAN_CODE','EAM_MAINTENANCE_TASK_CODE')
GROUP BY r.rule_code, r.rule_name, r.reset_type, r.sequence_length
ORDER BY r.rule_code;
