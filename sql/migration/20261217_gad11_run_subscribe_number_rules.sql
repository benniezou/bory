-- ============================================================
-- GAD-11 行政报表中心 批次9B：补发号规则（报表运行编号、导出任务编号、报表订阅编号、订阅发送编号）
--   GAD_REPORT_RUN                   报表运行编号       GAD-RRUNXXXXXX
--   GAD_REPORT_EXPORT                报表导出任务编号   GAD-REXPXXXXXX
--   GAD_REPORT_SUBSCRIPTION          报表订阅编号       GAD-RSUBXXXXXX
--   GAD_REPORT_SUBSCRIPTION_DELIVERY 报表订阅发送编号   GAD-RDLVXXXXXX
--
-- 规则 ID 段：202612171600000101 - 202612171600000104
-- 号段 ID 段：202612171600000381 - 202612171600000388
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_REPORT_RUN', 'GAD_REPORT_EXPORT',
--                           'GAD_REPORT_SUBSCRIPTION', 'GAD_REPORT_SUBSCRIPTION_DELIVERY');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_REPORT_RUN', 'GAD_REPORT_EXPORT',
--                         'GAD_REPORT_SUBSCRIPTION', 'GAD_REPORT_SUBSCRIPTION_DELIVERY');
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
    SELECT 202612171600000101 AS id, 'GAD_REPORT_RUN' AS rule_code,
           '报表运行编号' AS rule_name, 'GAD_REPORT_RUN' AS business_type,
           'GAD-RRUNXXXXXX（GAD-11 报表运行编号，创建运行记录时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000102, 'GAD_REPORT_EXPORT', '报表导出任务编号',
           'GAD_REPORT_EXPORT', 'GAD-REXPXXXXXX（GAD-11 报表导出任务编号，创建导出任务时发号，不回收）'
    UNION ALL SELECT 202612171600000103, 'GAD_REPORT_SUBSCRIPTION', '报表订阅编号',
           'GAD_REPORT_SUBSCRIPTION', 'GAD-RSUBXXXXXX（GAD-11 报表订阅编号，创建订阅时发号，不回收）'
    UNION ALL SELECT 202612171600000104, 'GAD_REPORT_SUBSCRIPTION_DELIVERY', '报表订阅发送编号',
           'GAD_REPORT_SUBSCRIPTION_DELIVERY', 'GAD-RDLVXXXXXX（GAD-11 报表订阅发送编号，创建发送记录时发号，不回收）'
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
    SELECT 202612171600000381 AS id, 'GAD_REPORT_RUN' AS rule_code,
           'rrun_prefix' AS segment_code, '报表运行编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-RRUN' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-RRUN' AS remark
    UNION ALL SELECT 202612171600000382, 'GAD_REPORT_RUN', 'rrun_seq', '报表运行编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000383, 'GAD_REPORT_EXPORT', 'rexp_prefix', '报表导出任务编号前缀',
           'FIXED', 'GAD-REXP', 1, '固定前缀 GAD-REXP'
    UNION ALL SELECT 202612171600000384, 'GAD_REPORT_EXPORT', 'rexp_seq', '报表导出任务编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000385, 'GAD_REPORT_SUBSCRIPTION', 'rsub_prefix', '报表订阅编号前缀',
           'FIXED', 'GAD-RSUB', 1, '固定前缀 GAD-RSUB'
    UNION ALL SELECT 202612171600000386, 'GAD_REPORT_SUBSCRIPTION', 'rsub_seq', '报表订阅编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000387, 'GAD_REPORT_SUBSCRIPTION_DELIVERY', 'rdlv_prefix',
           '报表订阅发送编号前缀', 'FIXED', 'GAD-RDLV', 1, '固定前缀 GAD-RDLV'
    UNION ALL SELECT 202612171600000388, 'GAD_REPORT_SUBSCRIPTION_DELIVERY', 'rdlv_seq',
           '报表订阅发送编号顺序号', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_REPORT_RUN', 'GAD_REPORT_EXPORT',
                             'GAD_REPORT_SUBSCRIPTION', 'GAD_REPORT_SUBSCRIPTION_DELIVERY')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_REPORT_RUN', 'GAD_REPORT_EXPORT',
                               'GAD_REPORT_SUBSCRIPTION', 'GAD_REPORT_SUBSCRIPTION_DELIVERY')) AS segments_added;
