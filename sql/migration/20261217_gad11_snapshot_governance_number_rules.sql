-- ============================================================
-- GAD-11 行政报表中心 批次9C：补发号规则（统计快照批次编号、集团汇总批次编号、数据质量检查编号）
--   GAD_REPORT_SNAPSHOT       统计快照批次编号   GAD-RSNPXXXXXX
--   GAD_REPORT_GROUP_SUMMARY  集团汇总批次编号   GAD-RGSMXXXXXX
--   GAD_REPORT_QUALITY_CHECK  数据质量检查编号   GAD-RCHKXXXXXX
--
-- 规则 ID 段：202612171600000105 - 202612171600000107
-- 号段 ID 段：202612171600000389 - 202612171600000394
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_REPORT_SNAPSHOT', 'GAD_REPORT_GROUP_SUMMARY',
--                           'GAD_REPORT_QUALITY_CHECK');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_REPORT_SNAPSHOT', 'GAD_REPORT_GROUP_SUMMARY',
--                         'GAD_REPORT_QUALITY_CHECK');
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
    SELECT 202612171600000105 AS id, 'GAD_REPORT_SNAPSHOT' AS rule_code,
           '统计快照批次编号' AS rule_name, 'GAD_REPORT_SNAPSHOT' AS business_type,
           'GAD-RSNPXXXXXX（GAD-11 统计快照批次编号，创建快照批次时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000106, 'GAD_REPORT_GROUP_SUMMARY', '集团汇总批次编号',
           'GAD_REPORT_GROUP_SUMMARY', 'GAD-RGSMXXXXXX（GAD-11 集团汇总批次编号，创建汇总批次时发号，不回收）'
    UNION ALL SELECT 202612171600000107, 'GAD_REPORT_QUALITY_CHECK', '数据质量检查编号',
           'GAD_REPORT_QUALITY_CHECK', 'GAD-RCHKXXXXXX（GAD-11 报表数据质量检查编号，登记检查记录时发号，不回收）'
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
    SELECT 202612171600000389 AS id, 'GAD_REPORT_SNAPSHOT' AS rule_code,
           'rsnp_prefix' AS segment_code, '统计快照批次编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-RSNP' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-RSNP' AS remark
    UNION ALL SELECT 202612171600000390, 'GAD_REPORT_SNAPSHOT', 'rsnp_seq', '统计快照批次编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000391, 'GAD_REPORT_GROUP_SUMMARY', 'rgsm_prefix', '集团汇总批次编号前缀',
           'FIXED', 'GAD-RGSM', 1, '固定前缀 GAD-RGSM'
    UNION ALL SELECT 202612171600000392, 'GAD_REPORT_GROUP_SUMMARY', 'rgsm_seq', '集团汇总批次编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000393, 'GAD_REPORT_QUALITY_CHECK', 'rchk_prefix', '数据质量检查编号前缀',
           'FIXED', 'GAD-RCHK', 1, '固定前缀 GAD-RCHK'
    UNION ALL SELECT 202612171600000394, 'GAD_REPORT_QUALITY_CHECK', 'rchk_seq', '数据质量检查编号顺序号',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_REPORT_SNAPSHOT', 'GAD_REPORT_GROUP_SUMMARY',
                             'GAD_REPORT_QUALITY_CHECK')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_REPORT_SNAPSHOT', 'GAD_REPORT_GROUP_SUMMARY',
                               'GAD_REPORT_QUALITY_CHECK')) AS segments_added;
