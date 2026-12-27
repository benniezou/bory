-- ============================================================
-- GAD-09 行政事务管理 批次2B：补发号规则（邮件快递 / 用印申请 / 实际用印 / 巡检记录 / 巡检整改）
--   GAD_MAIL_REGISTER              邮件快递登记编号  GAD-ML-XXXXXX
--   GAD_SEAL_APPLICATION           用印申请编号      GAD-SA-XXXXXX
--   GAD_SEAL_USAGE                 实际用印记录编号  GAD-SU-XXXXXX
--   GAD_INSPECTION_RECORD          行政巡检记录编号  GAD-IR-XXXXXX
--   GAD_INSPECTION_RECTIFICATION   行政巡检整改编号  GAD-RC-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 规则 ID 段：202612171600000032-202612171600000036
-- 号段 ID 段：202612171600000243-202612171600000252
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_MAIL_REGISTER', 'GAD_SEAL_APPLICATION', 'GAD_SEAL_USAGE',
--                           'GAD_INSPECTION_RECORD', 'GAD_INSPECTION_RECTIFICATION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_MAIL_REGISTER', 'GAD_SEAL_APPLICATION', 'GAD_SEAL_USAGE',
--                         'GAD_INSPECTION_RECORD', 'GAD_INSPECTION_RECTIFICATION');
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
    SELECT 202612171600000032 AS id, 'GAD_MAIL_REGISTER' AS rule_code,
           'GAD邮件快递登记编号' AS rule_name, 'GAD_MAIL_REGISTER' AS business_type,
           'GAD-ML-XXXXXX（GAD-09 批次2B 邮件快递收发登记）' AS remark
    UNION ALL SELECT 202612171600000033, 'GAD_SEAL_APPLICATION',
           'GAD用印申请编号', 'GAD_SEAL_APPLICATION',
           'GAD-SA-XXXXXX（GAD-09 批次2B 用印申请）'
    UNION ALL SELECT 202612171600000034, 'GAD_SEAL_USAGE',
           'GAD实际用印记录编号', 'GAD_SEAL_USAGE',
           'GAD-SU-XXXXXX（GAD-09 批次2B 实际用印记录）'
    UNION ALL SELECT 202612171600000035, 'GAD_INSPECTION_RECORD',
           'GAD行政巡检记录编号', 'GAD_INSPECTION_RECORD',
           'GAD-IR-XXXXXX（GAD-09 批次2B 行政巡检记录）'
    UNION ALL SELECT 202612171600000036, 'GAD_INSPECTION_RECTIFICATION',
           'GAD行政巡检整改编号', 'GAD_INSPECTION_RECTIFICATION',
           'GAD-RC-XXXXXX（GAD-09 批次2B 行政巡检整改记录）'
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
    SELECT 202612171600000243 AS id, 'GAD_MAIL_REGISTER' AS rule_code,
           'ml_prefix' AS segment_code, '邮件快递登记编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-ML' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-ML' AS remark
    UNION ALL SELECT 202612171600000244, 'GAD_MAIL_REGISTER', 'ml_seq', '邮件快递登记编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000245, 'GAD_SEAL_APPLICATION', 'sa_prefix', '用印申请编号前缀',
           'FIXED', 'GAD-SA', 1, '固定前缀 GAD-SA'
    UNION ALL SELECT 202612171600000246, 'GAD_SEAL_APPLICATION', 'sa_seq', '用印申请编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000247, 'GAD_SEAL_USAGE', 'su_prefix', '实际用印记录编号前缀',
           'FIXED', 'GAD-SU', 1, '固定前缀 GAD-SU'
    UNION ALL SELECT 202612171600000248, 'GAD_SEAL_USAGE', 'su_seq', '实际用印记录编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000249, 'GAD_INSPECTION_RECORD', 'ir_prefix', '行政巡检记录编号前缀',
           'FIXED', 'GAD-IR', 1, '固定前缀 GAD-IR'
    UNION ALL SELECT 202612171600000250, 'GAD_INSPECTION_RECORD', 'ir_seq', '行政巡检记录编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000251, 'GAD_INSPECTION_RECTIFICATION', 'rc_prefix', '行政巡检整改编号前缀',
           'FIXED', 'GAD-RC', 1, '固定前缀 GAD-RC'
    UNION ALL SELECT 202612171600000252, 'GAD_INSPECTION_RECTIFICATION', 'rc_seq', '行政巡检整改编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_MAIL_REGISTER', 'GAD_SEAL_APPLICATION', 'GAD_SEAL_USAGE',
                             'GAD_INSPECTION_RECORD', 'GAD_INSPECTION_RECTIFICATION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_MAIL_REGISTER', 'GAD_SEAL_APPLICATION', 'GAD_SEAL_USAGE',
                               'GAD_INSPECTION_RECORD', 'GAD_INSPECTION_RECTIFICATION')) AS segments_added;
