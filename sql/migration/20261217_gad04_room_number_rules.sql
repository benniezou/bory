-- ============================================================
-- GAD-04 会议管理 批次5A：补发号规则（会议室编码）
--   GAD_MEETING_ROOM   GAD会议室编码   GAD-MR-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_MEETING_ROOM');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_MEETING_ROOM');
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
    SELECT 202612171600000063 AS id, 'GAD_MEETING_ROOM' AS rule_code,
           'GAD会议室编码' AS rule_name, 'GAD_MEETING_ROOM' AS business_type,
           'GAD-MR-XXXXXX（GAD-04.1 会议室档案编码，建档时发号，不回收）' AS remark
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
    SELECT 202612171600000305 AS id, 'GAD_MEETING_ROOM' AS rule_code,
           'mr_prefix' AS segment_code, '会议室编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-MR' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-MR' AS remark
    UNION ALL SELECT 202612171600000306, 'GAD_MEETING_ROOM', 'mr_seq', '会议室编码序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_MEETING_ROOM')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_MEETING_ROOM')) AS segments_added;
