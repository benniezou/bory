-- ============================================================
-- GAD-04 会议管理 批次5B：补发号规则（会议预约 / 会议申请 / 会议安排单号）
--   GAD_MEETING_BOOKING       GAD会议室预约单号   GAD-MBXXXXXX
--   GAD_MEETING_APPLICATION   GAD会议申请单号     GAD-MAXXXXXX
--   GAD_MEETING_ARRANGEMENT   GAD会议安排单号     GAD-MARXXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_MEETING_BOOKING','GAD_MEETING_APPLICATION','GAD_MEETING_ARRANGEMENT');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_MEETING_BOOKING','GAD_MEETING_APPLICATION','GAD_MEETING_ARRANGEMENT');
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
    SELECT 202612171600000064 AS id, 'GAD_MEETING_BOOKING' AS rule_code,
           'GAD会议室预约单号' AS rule_name, 'GAD_MEETING_BOOKING' AS business_type,
           'GAD-MBXXXXXX（GAD-04 会议预约单号，创建预约时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000065, 'GAD_MEETING_APPLICATION',
           'GAD会议申请单号', 'GAD_MEETING_APPLICATION',
           'GAD-MAXXXXXX（GAD-04 会议申请单号，创建申请时发号，不回收）'
    UNION ALL SELECT 202612171600000066, 'GAD_MEETING_ARRANGEMENT',
           'GAD会议安排单号', 'GAD_MEETING_ARRANGEMENT',
           'GAD-MARXXXXXX（GAD-04 会议安排单号，创建安排时发号，不回收）'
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
    SELECT 202612171600000307 AS id, 'GAD_MEETING_BOOKING' AS rule_code,
           'mb_prefix' AS segment_code, '会议预约单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-MB' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-MB' AS remark
    UNION ALL SELECT 202612171600000308, 'GAD_MEETING_BOOKING', 'mb_seq', '会议预约单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000309, 'GAD_MEETING_APPLICATION',
           'ma_prefix', '会议申请单号前缀', 'FIXED', 'GAD-MA', 1, '固定前缀 GAD-MA'
    UNION ALL SELECT 202612171600000310, 'GAD_MEETING_APPLICATION',
           'ma_seq', '会议申请单号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000311, 'GAD_MEETING_ARRANGEMENT',
           'mar_prefix', '会议安排单号前缀', 'FIXED', 'GAD-MAR', 1, '固定前缀 GAD-MAR'
    UNION ALL SELECT 202612171600000312, 'GAD_MEETING_ARRANGEMENT',
           'mar_seq', '会议安排单号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_MEETING_BOOKING','GAD_MEETING_APPLICATION','GAD_MEETING_ARRANGEMENT')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_MEETING_BOOKING','GAD_MEETING_APPLICATION','GAD_MEETING_ARRANGEMENT')) AS segments_added;
