-- ============================================================
-- GAD-04 会议管理 批次5E：补发号规则（会议纪要编号 / 会议决议编号 / 会议费用登记编号）
--   GAD_MEETING_MINUTES     GAD会议纪要编号       GAD-MM-XXXXXX
--   GAD_MEETING_RESOLUTION  GAD会议决议编号       GAD-MRS-XXXXXX
--   GAD_MEETING_EXPENSE     GAD会议费用登记编号   GAD-ME-XXXXXX
--
-- 规则 ID 段：202612171600000071 - 202612171600000073
-- 号段 ID 段：202612171600000321 - 202612171600000326
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_MEETING_MINUTES', 'GAD_MEETING_RESOLUTION', 'GAD_MEETING_EXPENSE');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_MEETING_MINUTES', 'GAD_MEETING_RESOLUTION', 'GAD_MEETING_EXPENSE');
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
    SELECT 202612171600000071 AS id, 'GAD_MEETING_MINUTES' AS rule_code,
           'GAD会议纪要编号' AS rule_name, 'GAD_MEETING_MINUTES' AS business_type,
           'GAD-MM-XXXXXX（GAD-04.15 会议纪要编号，新建纪要时发号）' AS remark
    UNION ALL SELECT 202612171600000072, 'GAD_MEETING_RESOLUTION',
           'GAD会议决议编号', 'GAD_MEETING_RESOLUTION',
           'GAD-MRS-XXXXXX（GAD-04.16 会议决议事项编号，新建决议时发号）'
    UNION ALL SELECT 202612171600000073, 'GAD_MEETING_EXPENSE',
           'GAD会议费用登记编号', 'GAD_MEETING_EXPENSE',
           'GAD-ME-XXXXXX（GAD-04.17 会议费用登记编号，新建费用登记时发号）'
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
    SELECT 202612171600000321 AS id, 'GAD_MEETING_MINUTES' AS rule_code,
           'mm_prefix' AS segment_code, '纪要编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-MM' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-MM' AS remark
    UNION ALL SELECT 202612171600000322, 'GAD_MEETING_MINUTES', 'mm_seq', '纪要编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000323, 'GAD_MEETING_RESOLUTION', 'mrs_prefix', '决议编号前缀',
           'FIXED', 'GAD-MRS', 1, '固定前缀 GAD-MRS'
    UNION ALL SELECT 202612171600000324, 'GAD_MEETING_RESOLUTION', 'mrs_seq', '决议编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000325, 'GAD_MEETING_EXPENSE', 'me_prefix', '费用登记编号前缀',
           'FIXED', 'GAD-ME', 1, '固定前缀 GAD-ME'
    UNION ALL SELECT 202612171600000326, 'GAD_MEETING_EXPENSE', 'me_seq', '费用登记编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_MEETING_MINUTES', 'GAD_MEETING_RESOLUTION', 'GAD_MEETING_EXPENSE')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_MEETING_MINUTES', 'GAD_MEETING_RESOLUTION', 'GAD_MEETING_EXPENSE')) AS segments_added;
