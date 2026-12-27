-- ============================================================
-- GAD-06 宿舍管理 批次6C：补发号规则（维修单号 / 检查计划编号 / 检查记录编号 / 整改任务编号）
--   GAD_DORM_MAINTENANCE       GAD宿舍维修单号       GAD-DMXXXXXX
--   GAD_DORM_INSPECTION_PLAN   GAD宿舍检查计划编号   GAD-DIPXXXXXX
--   GAD_DORM_INSPECTION        GAD宿舍检查记录编号   GAD-DIXXXXXX
--   GAD_DORM_RECTIFICATION     GAD宿舍整改任务编号   GAD-DRXXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_DORM_MAINTENANCE','GAD_DORM_INSPECTION_PLAN',
--                           'GAD_DORM_INSPECTION','GAD_DORM_RECTIFICATION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_DORM_MAINTENANCE','GAD_DORM_INSPECTION_PLAN',
--                         'GAD_DORM_INSPECTION','GAD_DORM_RECTIFICATION');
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
    SELECT 202612171600000079 AS id, 'GAD_DORM_MAINTENANCE' AS rule_code,
           'GAD宿舍维修单号' AS rule_name, 'GAD_DORM_MAINTENANCE' AS business_type,
           'GAD-DMXXXXXX（GAD-06 宿舍维修单号，创建维修申请时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000080, 'GAD_DORM_INSPECTION_PLAN',
           'GAD宿舍检查计划编号', 'GAD_DORM_INSPECTION_PLAN',
           'GAD-DIPXXXXXX（GAD-06 宿舍检查计划编号，创建检查计划时发号，不回收）'
    UNION ALL SELECT 202612171600000081, 'GAD_DORM_INSPECTION',
           'GAD宿舍检查记录编号', 'GAD_DORM_INSPECTION',
           'GAD-DIXXXXXX（GAD-06 宿舍检查记录编号，创建检查记录时发号，不回收）'
    UNION ALL SELECT 202612171600000082, 'GAD_DORM_RECTIFICATION',
           'GAD宿舍整改任务编号', 'GAD_DORM_RECTIFICATION',
           'GAD-DRXXXXXX（GAD-06 宿舍整改任务编号，创建整改任务时发号，不回收）'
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
    SELECT 202612171600000337 AS id, 'GAD_DORM_MAINTENANCE' AS rule_code,
           'dm_prefix' AS segment_code, '维修单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-DM' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-DM' AS remark
    UNION ALL SELECT 202612171600000338, 'GAD_DORM_MAINTENANCE', 'dm_seq', '维修单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000339, 'GAD_DORM_INSPECTION_PLAN',
           'dip_prefix', '检查计划编号前缀', 'FIXED', 'GAD-DIP', 1, '固定前缀 GAD-DIP'
    UNION ALL SELECT 202612171600000340, 'GAD_DORM_INSPECTION_PLAN',
           'dip_seq', '检查计划编号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000341, 'GAD_DORM_INSPECTION',
           'di_prefix', '检查记录编号前缀', 'FIXED', 'GAD-DI', 1, '固定前缀 GAD-DI'
    UNION ALL SELECT 202612171600000342, 'GAD_DORM_INSPECTION',
           'di_seq', '检查记录编号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000343, 'GAD_DORM_RECTIFICATION',
           'dr_prefix', '整改任务编号前缀', 'FIXED', 'GAD-DR', 1, '固定前缀 GAD-DR'
    UNION ALL SELECT 202612171600000344, 'GAD_DORM_RECTIFICATION',
           'dr_seq', '整改任务编号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_DORM_MAINTENANCE','GAD_DORM_INSPECTION_PLAN',
                             'GAD_DORM_INSPECTION','GAD_DORM_RECTIFICATION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_DORM_MAINTENANCE','GAD_DORM_INSPECTION_PLAN',
                               'GAD_DORM_INSPECTION','GAD_DORM_RECTIFICATION')) AS segments_added;
