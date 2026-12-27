-- ============================================================
-- GAD-06 宿舍管理 批次6E：补发号规则（宿舍访客登记 / 公共区域使用 / 业务异常 编号）
--   GAD_DORM_VISITOR       GAD宿舍访客登记编号      GAD-DV-XXXXXX
--   GAD_DORM_COMMON_AREA   GAD宿舍公共区域使用编号  GAD-DCA-XXXXXX
--   GAD_DORM_EXCEPTION     GAD宿舍业务异常编号      GAD-DE-XXXXXX
--
-- 规则 ID 段：202612171600000084 - 202612171600000086
-- 号段 ID 段：202612171600000347 - 202612171600000352
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_DORM_VISITOR', 'GAD_DORM_COMMON_AREA', 'GAD_DORM_EXCEPTION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_DORM_VISITOR', 'GAD_DORM_COMMON_AREA', 'GAD_DORM_EXCEPTION');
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
    SELECT 202612171600000084 AS id, 'GAD_DORM_VISITOR' AS rule_code,
           'GAD宿舍访客登记编号' AS rule_name, 'GAD_DORM_VISITOR' AS business_type,
           'GAD-DV-XXXXXX（GAD-06.27 宿舍访客登记编号，新建访客登记时发号）' AS remark
    UNION ALL SELECT 202612171600000085, 'GAD_DORM_COMMON_AREA',
           'GAD宿舍公共区域使用编号', 'GAD_DORM_COMMON_AREA',
           'GAD-DCA-XXXXXX（GAD-06.28 宿舍公共区域使用编号，新建使用记录时发号）'
    UNION ALL SELECT 202612171600000086, 'GAD_DORM_EXCEPTION',
           'GAD宿舍业务异常编号', 'GAD_DORM_EXCEPTION',
           'GAD-DE-XXXXXX（GAD-06.29 宿舍业务异常编号，新建异常记录时发号）'
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = x.rule_code OR r.id = x.id
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612171600000347 AS id, 'GAD_DORM_VISITOR' AS rule_code,
           'dv_prefix' AS segment_code, '访客登记编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-DV' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-DV' AS remark
    UNION ALL SELECT 202612171600000348, 'GAD_DORM_VISITOR', 'dv_seq', '访客登记编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000349, 'GAD_DORM_COMMON_AREA', 'dca_prefix', '公共区域使用编号前缀',
           'FIXED', 'GAD-DCA', 1, '固定前缀 GAD-DCA'
    UNION ALL SELECT 202612171600000350, 'GAD_DORM_COMMON_AREA', 'dca_seq', '公共区域使用编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000351, 'GAD_DORM_EXCEPTION', 'de_prefix', '业务异常编号前缀',
           'FIXED', 'GAD-DE', 1, '固定前缀 GAD-DE'
    UNION ALL SELECT 202612171600000352, 'GAD_DORM_EXCEPTION', 'de_seq', '业务异常编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_DORM_VISITOR', 'GAD_DORM_COMMON_AREA', 'GAD_DORM_EXCEPTION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_DORM_VISITOR', 'GAD_DORM_COMMON_AREA', 'GAD_DORM_EXCEPTION')) AS segments_added;
