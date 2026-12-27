-- ============================================================
-- GAD-04 会议管理 批次5D：补发号规则（会议服务申请单号 / 会议服务执行记录编号 / 会议现场异常编号）
--   GAD_MEETING_SERVICE             GAD会议服务申请单号       GAD-MSXXXXXX
--   GAD_MEETING_SERVICE_EXECUTION   GAD会议服务执行记录编号   GAD-MSEXXXXXX
--   GAD_MEETING_EXCEPTION           GAD会议现场异常编号       GAD-MEXXXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_MEETING_SERVICE','GAD_MEETING_SERVICE_EXECUTION','GAD_MEETING_EXCEPTION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_MEETING_SERVICE','GAD_MEETING_SERVICE_EXECUTION','GAD_MEETING_EXCEPTION');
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
    SELECT 202612171600000068 AS id, 'GAD_MEETING_SERVICE' AS rule_code,
           'GAD会议服务申请单号' AS rule_name, 'GAD_MEETING_SERVICE' AS business_type,
           'GAD-MSXXXXXX（GAD-04 会议服务申请单号，创建服务申请时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000069, 'GAD_MEETING_SERVICE_EXECUTION',
           'GAD会议服务执行记录编号', 'GAD_MEETING_SERVICE_EXECUTION',
           'GAD-MSEXXXXXX（GAD-04 会议服务执行记录编号，创建执行记录时发号，不回收）'
    UNION ALL SELECT 202612171600000070, 'GAD_MEETING_EXCEPTION',
           'GAD会议现场异常编号', 'GAD_MEETING_EXCEPTION',
           'GAD-MEXXXXXXX（GAD-04 会议现场异常编号，登记现场异常时发号，不回收）'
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
    SELECT 202612171600000315 AS id, 'GAD_MEETING_SERVICE' AS rule_code,
           'ms_prefix' AS segment_code, '会议服务申请单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-MS' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-MS' AS remark
    UNION ALL SELECT 202612171600000316, 'GAD_MEETING_SERVICE', 'ms_seq', '会议服务申请单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000317, 'GAD_MEETING_SERVICE_EXECUTION',
           'mse_prefix', '会议服务执行记录编号前缀', 'FIXED', 'GAD-MSE', 1, '固定前缀 GAD-MSE'
    UNION ALL SELECT 202612171600000318, 'GAD_MEETING_SERVICE_EXECUTION',
           'mse_seq', '会议服务执行记录编号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000319, 'GAD_MEETING_EXCEPTION',
           'mex_prefix', '会议现场异常编号前缀', 'FIXED', 'GAD-MEX', 1, '固定前缀 GAD-MEX'
    UNION ALL SELECT 202612171600000320, 'GAD_MEETING_EXCEPTION',
           'mex_seq', '会议现场异常编号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_MEETING_SERVICE','GAD_MEETING_SERVICE_EXECUTION','GAD_MEETING_EXCEPTION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_MEETING_SERVICE','GAD_MEETING_SERVICE_EXECUTION','GAD_MEETING_EXCEPTION')) AS segments_added;
