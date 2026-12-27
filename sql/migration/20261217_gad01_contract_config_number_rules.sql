-- ============================================================
-- GAD-01 行政基础管理 批次1A：补行政合同发号规则
--   GAD_CONTRACT  合同编号 GAD-CTR-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_CONTRACT');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_CONTRACT');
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
    SELECT 202612171600000027 AS id, 'GAD_CONTRACT' AS rule_code,
           'GAD行政合同编号' AS rule_name, 'GAD_CONTRACT' AS business_type,
           'GAD-CTR-XXXXXX（GAD-01.04 行政合同）' AS remark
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
    SELECT 202612171600000233 AS id, 'GAD_CONTRACT' AS rule_code,
           'ctr_prefix' AS segment_code, '合同编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-CTR' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-CTR' AS remark
    UNION ALL SELECT 202612171600000234, 'GAD_CONTRACT', 'ctr_seq', '合同编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_CONTRACT')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_CONTRACT')) AS segments_added;
