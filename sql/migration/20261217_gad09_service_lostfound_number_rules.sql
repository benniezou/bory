-- ============================================================
-- GAD-09 行政事务管理 批次2A：补发号规则（行政服务申请 / 处理记录 / 失物招领 / 失物认领）
--   GAD_SERVICE_REQUEST  行政服务申请单号  GAD-SR-XXXXXX
--   GAD_SERVICE_HANDLING 行政事务处理记录号 GAD-SH-XXXXXX
--   GAD_LOST_FOUND       失物招领编号      GAD-LF-XXXXXX
--   GAD_LOST_FOUND_CLAIM 失物认领编号      GAD-LC-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_SERVICE_REQUEST', 'GAD_SERVICE_HANDLING',
--                           'GAD_LOST_FOUND', 'GAD_LOST_FOUND_CLAIM');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_SERVICE_REQUEST', 'GAD_SERVICE_HANDLING',
--                         'GAD_LOST_FOUND', 'GAD_LOST_FOUND_CLAIM');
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
    SELECT 202612171600000028 AS id, 'GAD_SERVICE_REQUEST' AS rule_code,
           'GAD行政服务申请单号' AS rule_name, 'GAD_SERVICE_REQUEST' AS business_type,
           'GAD-SR-XXXXXX（GAD-09.3 行政服务申请单）' AS remark
    UNION ALL SELECT 202612171600000029, 'GAD_SERVICE_HANDLING',
           'GAD行政事务处理记录号', 'GAD_SERVICE_HANDLING',
           'GAD-SH-XXXXXX（GAD-09.4 行政事务处理记录）'
    UNION ALL SELECT 202612171600000030, 'GAD_LOST_FOUND',
           'GAD失物招领编号', 'GAD_LOST_FOUND',
           'GAD-LF-XXXXXX（GAD-09.18 失物招领登记）'
    UNION ALL SELECT 202612171600000031, 'GAD_LOST_FOUND_CLAIM',
           'GAD失物认领编号', 'GAD_LOST_FOUND_CLAIM',
           'GAD-LC-XXXXXX（GAD-09.19 失物认领申请）'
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
    SELECT 202612171600000235 AS id, 'GAD_SERVICE_REQUEST' AS rule_code,
           'sr_prefix' AS segment_code, '服务申请单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-SR' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-SR' AS remark
    UNION ALL SELECT 202612171600000236, 'GAD_SERVICE_REQUEST', 'sr_seq', '服务申请单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000237, 'GAD_SERVICE_HANDLING', 'sh_prefix', '处理记录号前缀',
           'FIXED', 'GAD-SH', 1, '固定前缀 GAD-SH'
    UNION ALL SELECT 202612171600000238, 'GAD_SERVICE_HANDLING', 'sh_seq', '处理记录号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000239, 'GAD_LOST_FOUND', 'lf_prefix', '失物招领编号前缀',
           'FIXED', 'GAD-LF', 1, '固定前缀 GAD-LF'
    UNION ALL SELECT 202612171600000240, 'GAD_LOST_FOUND', 'lf_seq', '失物招领编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000241, 'GAD_LOST_FOUND_CLAIM', 'lc_prefix', '失物认领编号前缀',
           'FIXED', 'GAD-LC', 1, '固定前缀 GAD-LC'
    UNION ALL SELECT 202612171600000242, 'GAD_LOST_FOUND_CLAIM', 'lc_seq', '失物认领编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_SERVICE_REQUEST', 'GAD_SERVICE_HANDLING',
                             'GAD_LOST_FOUND', 'GAD_LOST_FOUND_CLAIM')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_SERVICE_REQUEST', 'GAD_SERVICE_HANDLING',
                               'GAD_LOST_FOUND', 'GAD_LOST_FOUND_CLAIM')) AS segments_added;
