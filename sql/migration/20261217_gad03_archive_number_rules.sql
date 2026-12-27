-- ============================================================
-- GAD-03 办公资源管理 批次4B：补发号规则（资源档案编码 / 资源转换单号）
--   GAD_RESOURCE              GAD资源编码     GAD-RS-XXXXXX
--   GAD_RESOURCE_CONVERSION   GAD资源批次转换单号 GAD-RCV-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_RESOURCE', 'GAD_RESOURCE_CONVERSION');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_RESOURCE', 'GAD_RESOURCE_CONVERSION');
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
    SELECT 202612171600000050 AS id, 'GAD_RESOURCE' AS rule_code,
           'GAD资源编码' AS rule_name, 'GAD_RESOURCE' AS business_type,
           'GAD-RS-XXXXXX（GAD-03.2 资源档案编码，建档确认时发号）' AS remark
    UNION ALL SELECT 202612171600000051, 'GAD_RESOURCE_CONVERSION',
           'GAD资源批次转换单号', 'GAD_RESOURCE_CONVERSION',
           'GAD-RCV-XXXXXX（GAD-03.2 资源转换）'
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
    SELECT 202612171600000279 AS id, 'GAD_RESOURCE' AS rule_code,
           'res_prefix' AS segment_code, '资源编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-RS' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-RS' AS remark
    UNION ALL SELECT 202612171600000280, 'GAD_RESOURCE', 'res_seq', '资源编码序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000281, 'GAD_RESOURCE_CONVERSION', 'rcv_prefix', '转换单号前缀',
           'FIXED', 'GAD-RCV', 1, '固定前缀 GAD-RCV'
    UNION ALL SELECT 202612171600000282, 'GAD_RESOURCE_CONVERSION', 'rcv_seq', '转换单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_RESOURCE', 'GAD_RESOURCE_CONVERSION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_RESOURCE', 'GAD_RESOURCE_CONVERSION')) AS segments_added;
