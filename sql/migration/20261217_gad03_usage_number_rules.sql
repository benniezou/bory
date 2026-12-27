-- ============================================================
-- GAD-03 办公资源管理 批次4D：补发号规则（共享预约 / 借用 / 维护 / 检查 / 异常）
--   GAD_RESOURCE_BOOKING       GAD资源共享预约单号 GAD-RB-XXXXXX
--   GAD_RESOURCE_LOAN          GAD资源借用单号     GAD-RL-XXXXXX
--   GAD_RESOURCE_MAINTENANCE   GAD资源维护单号     GAD-RM-XXXXXX
--   GAD_RESOURCE_INSPECTION    GAD资源检查单号     GAD-RIN-XXXXXX
--   GAD_RESOURCE_EXCEPTION     GAD资源异常编号     GAD-REP-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_RESOURCE_BOOKING', 'GAD_RESOURCE_LOAN', 'GAD_RESOURCE_MAINTENANCE',
--                           'GAD_RESOURCE_INSPECTION', 'GAD_RESOURCE_EXCEPTION');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_RESOURCE_BOOKING', 'GAD_RESOURCE_LOAN',
--     'GAD_RESOURCE_MAINTENANCE', 'GAD_RESOURCE_INSPECTION', 'GAD_RESOURCE_EXCEPTION');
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
    SELECT 202612171600000058 AS id, 'GAD_RESOURCE_BOOKING' AS rule_code,
           'GAD资源共享预约单号' AS rule_name, 'GAD_RESOURCE_BOOKING' AS business_type,
           'GAD-RB-XXXXXX（GAD-03.5 资源共享预约）' AS remark
    UNION ALL SELECT 202612171600000059, 'GAD_RESOURCE_LOAN',
           'GAD资源借用单号', 'GAD_RESOURCE_LOAN',
           'GAD-RL-XXXXXX（GAD-03.5 资源借用）'
    UNION ALL SELECT 202612171600000060, 'GAD_RESOURCE_MAINTENANCE',
           'GAD资源维护单号', 'GAD_RESOURCE_MAINTENANCE',
           'GAD-RM-XXXXXX（GAD-03.5 资源维护）'
    UNION ALL SELECT 202612171600000061, 'GAD_RESOURCE_INSPECTION',
           'GAD资源检查单号', 'GAD_RESOURCE_INSPECTION',
           'GAD-RIN-XXXXXX（GAD-03.5 资源检查）'
    UNION ALL SELECT 202612171600000062, 'GAD_RESOURCE_EXCEPTION',
           'GAD资源异常编号', 'GAD_RESOURCE_EXCEPTION',
           'GAD-REP-XXXXXX（GAD-03.5 资源异常）'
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
    SELECT 202612171600000295 AS id, 'GAD_RESOURCE_BOOKING' AS rule_code,
           'rb_prefix' AS segment_code, '预约单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-RB' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-RB' AS remark
    UNION ALL SELECT 202612171600000296, 'GAD_RESOURCE_BOOKING', 'rb_seq', '预约单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000297, 'GAD_RESOURCE_LOAN', 'rl_prefix', '借用单号前缀',
           'FIXED', 'GAD-RL', 1, '固定前缀 GAD-RL'
    UNION ALL SELECT 202612171600000298, 'GAD_RESOURCE_LOAN', 'rl_seq', '借用单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000299, 'GAD_RESOURCE_MAINTENANCE', 'rm_prefix', '维护单号前缀',
           'FIXED', 'GAD-RM', 1, '固定前缀 GAD-RM'
    UNION ALL SELECT 202612171600000300, 'GAD_RESOURCE_MAINTENANCE', 'rm_seq', '维护单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000301, 'GAD_RESOURCE_INSPECTION', 'rin_prefix', '检查单号前缀',
           'FIXED', 'GAD-RIN', 1, '固定前缀 GAD-RIN'
    UNION ALL SELECT 202612171600000302, 'GAD_RESOURCE_INSPECTION', 'rin_seq', '检查单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000303, 'GAD_RESOURCE_EXCEPTION', 'rep_prefix', '异常编号前缀',
           'FIXED', 'GAD-REP', 1, '固定前缀 GAD-REP'
    UNION ALL SELECT 202612171600000304, 'GAD_RESOURCE_EXCEPTION', 'rep_seq', '异常编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_RESOURCE_BOOKING', 'GAD_RESOURCE_LOAN', 'GAD_RESOURCE_MAINTENANCE',
                             'GAD_RESOURCE_INSPECTION', 'GAD_RESOURCE_EXCEPTION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_RESOURCE_BOOKING', 'GAD_RESOURCE_LOAN', 'GAD_RESOURCE_MAINTENANCE',
                               'GAD_RESOURCE_INSPECTION', 'GAD_RESOURCE_EXCEPTION')) AS segments_added;
