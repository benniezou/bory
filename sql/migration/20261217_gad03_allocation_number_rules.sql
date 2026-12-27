-- ============================================================
-- GAD-03 办公资源管理 批次4C1：补发号规则（分配申请/正式分配/资源交接/资源回收）
--   GAD_RESOURCE_ALLOCATION_APP   GAD资源分配申请单号  GAD-RAP-XXXXXX
--   GAD_RESOURCE_ALLOCATION       GAD资源分配单号      GAD-RA-XXXXXX
--   GAD_RESOURCE_HANDOVER         GAD资源交接单号      GAD-RH-XXXXXX
--   GAD_RESOURCE_RECOVERY         GAD资源回收单号      GAD-RR-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_RESOURCE_ALLOCATION_APP', 'GAD_RESOURCE_ALLOCATION',
--                           'GAD_RESOURCE_HANDOVER', 'GAD_RESOURCE_RECOVERY');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_RESOURCE_ALLOCATION_APP', 'GAD_RESOURCE_ALLOCATION',
--                                                   'GAD_RESOURCE_HANDOVER', 'GAD_RESOURCE_RECOVERY');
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
    SELECT 202612171600000052 AS id, 'GAD_RESOURCE_ALLOCATION_APP' AS rule_code,
           'GAD资源分配申请单号' AS rule_name, 'GAD_RESOURCE_ALLOCATION_APP' AS business_type,
           'GAD-RAP-XXXXXX（GAD-03.3 分配申请）' AS remark
    UNION ALL SELECT 202612171600000053, 'GAD_RESOURCE_ALLOCATION',
           'GAD资源分配单号', 'GAD_RESOURCE_ALLOCATION',
           'GAD-RA-XXXXXX（GAD-03.3 正式分配）'
    UNION ALL SELECT 202612171600000054, 'GAD_RESOURCE_HANDOVER',
           'GAD资源交接单号', 'GAD_RESOURCE_HANDOVER',
           'GAD-RH-XXXXXX（GAD-03.3 资源交接）'
    UNION ALL SELECT 202612171600000055, 'GAD_RESOURCE_RECOVERY',
           'GAD资源回收单号', 'GAD_RESOURCE_RECOVERY',
           'GAD-RR-XXXXXX（GAD-03.3 资源回收）'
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
    SELECT 202612171600000283 AS id, 'GAD_RESOURCE_ALLOCATION_APP' AS rule_code,
           'rap_prefix' AS segment_code, '分配申请单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-RAP' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-RAP' AS remark
    UNION ALL SELECT 202612171600000284, 'GAD_RESOURCE_ALLOCATION_APP', 'rap_seq', '分配申请单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000285, 'GAD_RESOURCE_ALLOCATION', 'ra_prefix', '分配单号前缀',
           'FIXED', 'GAD-RA', 1, '固定前缀 GAD-RA'
    UNION ALL SELECT 202612171600000286, 'GAD_RESOURCE_ALLOCATION', 'ra_seq', '分配单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000287, 'GAD_RESOURCE_HANDOVER', 'rh_prefix', '交接单号前缀',
           'FIXED', 'GAD-RH', 1, '固定前缀 GAD-RH'
    UNION ALL SELECT 202612171600000288, 'GAD_RESOURCE_HANDOVER', 'rh_seq', '交接单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000289, 'GAD_RESOURCE_RECOVERY', 'rr_prefix', '回收单号前缀',
           'FIXED', 'GAD-RR', 1, '固定前缀 GAD-RR'
    UNION ALL SELECT 202612171600000290, 'GAD_RESOURCE_RECOVERY', 'rr_seq', '回收单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_RESOURCE_ALLOCATION_APP', 'GAD_RESOURCE_ALLOCATION',
                             'GAD_RESOURCE_HANDOVER', 'GAD_RESOURCE_RECOVERY')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_RESOURCE_ALLOCATION_APP', 'GAD_RESOURCE_ALLOCATION',
                               'GAD_RESOURCE_HANDOVER', 'GAD_RESOURCE_RECOVERY')) AS segments_added;
