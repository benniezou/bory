-- ============================================================
-- GAD-03 办公资源管理 批次4C2：补发号规则（资源导入批次号 / 资源导出任务编号）
--   GAD_RESOURCE_IMPORT   GAD资源导入批次号    GAD-RIM-XXXXXX
--   GAD_RESOURCE_EXPORT   GAD资源导出任务编号  GAD-REX-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_RESOURCE_IMPORT', 'GAD_RESOURCE_EXPORT');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_RESOURCE_IMPORT', 'GAD_RESOURCE_EXPORT');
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
    SELECT 202612171600000056 AS id, 'GAD_RESOURCE_IMPORT' AS rule_code,
           'GAD资源导入批次号' AS rule_name, 'GAD_RESOURCE_IMPORT' AS business_type,
           'GAD-RIM-XXXXXX（GAD-03.4 资源导入批次）' AS remark
    UNION ALL SELECT 202612171600000057, 'GAD_RESOURCE_EXPORT',
           'GAD资源导出任务编号', 'GAD_RESOURCE_EXPORT',
           'GAD-REX-XXXXXX（GAD-03.4 资源导出）'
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
    SELECT 202612171600000291 AS id, 'GAD_RESOURCE_IMPORT' AS rule_code,
           'rim_prefix' AS segment_code, '导入批次号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-RIM' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-RIM' AS remark
    UNION ALL SELECT 202612171600000292, 'GAD_RESOURCE_IMPORT', 'rim_seq', '导入批次号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000293, 'GAD_RESOURCE_EXPORT', 'rex_prefix', '导出任务编号前缀',
           'FIXED', 'GAD-REX', 1, '固定前缀 GAD-REX'
    UNION ALL SELECT 202612171600000294, 'GAD_RESOURCE_EXPORT', 'rex_seq', '导出任务编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_RESOURCE_IMPORT', 'GAD_RESOURCE_EXPORT')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_RESOURCE_IMPORT', 'GAD_RESOURCE_EXPORT')) AS segments_added;
