-- ============================================================
-- GAD-08 车辆管理 批次3C：补发号规则（维修保养 / 费用 / 违章 / 事故 / 异常 / 叉车运行记录）
--   GAD_VEHICLE_MAINTENANCE  GAD车辆维修保养编号   GAD-VMT-XXXXXX
--   GAD_VEHICLE_EXPENSE      GAD车辆费用编号       GAD-VEX-XXXXXX
--   GAD_VEHICLE_VIOLATION    GAD车辆违章编号       GAD-VVO-XXXXXX
--   GAD_VEHICLE_ACCIDENT     GAD车辆事故编号       GAD-VAC-XXXXXX
--   GAD_VEHICLE_EXCEPTION    GAD车辆异常编号       GAD-VEP-XXXXXX
--   GAD_FORKLIFT_OPERATION   GAD叉车运行记录编号   GAD-VFO-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_VEHICLE_MAINTENANCE', 'GAD_VEHICLE_EXPENSE',
--                           'GAD_VEHICLE_VIOLATION', 'GAD_VEHICLE_ACCIDENT',
--                           'GAD_VEHICLE_EXCEPTION', 'GAD_FORKLIFT_OPERATION');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_VEHICLE_MAINTENANCE', 'GAD_VEHICLE_EXPENSE',
--                         'GAD_VEHICLE_VIOLATION', 'GAD_VEHICLE_ACCIDENT',
--                         'GAD_VEHICLE_EXCEPTION', 'GAD_FORKLIFT_OPERATION');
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
    SELECT 202612171600000044 AS id, 'GAD_VEHICLE_MAINTENANCE' AS rule_code,
           'GAD车辆维修保养编号' AS rule_name, 'GAD_VEHICLE_MAINTENANCE' AS business_type,
           'GAD-VMT-XXXXXX（GAD-08 车辆维修保养单）' AS remark
    UNION ALL SELECT 202612171600000045, 'GAD_VEHICLE_EXPENSE',
           'GAD车辆费用编号', 'GAD_VEHICLE_EXPENSE',
           'GAD-VEX-XXXXXX（GAD-08 车辆费用登记）'
    UNION ALL SELECT 202612171600000046, 'GAD_VEHICLE_VIOLATION',
           'GAD车辆违章编号', 'GAD_VEHICLE_VIOLATION',
           'GAD-VVO-XXXXXX（GAD-08 车辆违章记录）'
    UNION ALL SELECT 202612171600000047, 'GAD_VEHICLE_ACCIDENT',
           'GAD车辆事故编号', 'GAD_VEHICLE_ACCIDENT',
           'GAD-VAC-XXXXXX（GAD-08 车辆事故记录）'
    UNION ALL SELECT 202612171600000048, 'GAD_VEHICLE_EXCEPTION',
           'GAD车辆异常编号', 'GAD_VEHICLE_EXCEPTION',
           'GAD-VEP-XXXXXX（GAD-08 车辆异常登记）'
    UNION ALL SELECT 202612171600000049, 'GAD_FORKLIFT_OPERATION',
           'GAD叉车运行记录编号', 'GAD_FORKLIFT_OPERATION',
           'GAD-VFO-XXXXXX（GAD-08 叉车操作运行记录）'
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
    SELECT 202612171600000267 AS id, 'GAD_VEHICLE_MAINTENANCE' AS rule_code,
           'vmt_prefix' AS segment_code, '维修保养单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-VMT' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-VMT' AS remark
    UNION ALL SELECT 202612171600000268, 'GAD_VEHICLE_MAINTENANCE', 'vmt_seq', '维修保养单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000269, 'GAD_VEHICLE_EXPENSE', 'vex_prefix', '费用编号前缀',
           'FIXED', 'GAD-VEX', 1, '固定前缀 GAD-VEX'
    UNION ALL SELECT 202612171600000270, 'GAD_VEHICLE_EXPENSE', 'vex_seq', '费用编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000271, 'GAD_VEHICLE_VIOLATION', 'vvo_prefix', '违章记录号前缀',
           'FIXED', 'GAD-VVO', 1, '固定前缀 GAD-VVO'
    UNION ALL SELECT 202612171600000272, 'GAD_VEHICLE_VIOLATION', 'vvo_seq', '违章记录号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000273, 'GAD_VEHICLE_ACCIDENT', 'vac_prefix', '事故记录号前缀',
           'FIXED', 'GAD-VAC', 1, '固定前缀 GAD-VAC'
    UNION ALL SELECT 202612171600000274, 'GAD_VEHICLE_ACCIDENT', 'vac_seq', '事故记录号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000275, 'GAD_VEHICLE_EXCEPTION', 'vep_prefix', '异常记录号前缀',
           'FIXED', 'GAD-VEP', 1, '固定前缀 GAD-VEP'
    UNION ALL SELECT 202612171600000276, 'GAD_VEHICLE_EXCEPTION', 'vep_seq', '异常记录号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000277, 'GAD_FORKLIFT_OPERATION', 'vfo_prefix', '叉车运行记录号前缀',
           'FIXED', 'GAD-VFO', 1, '固定前缀 GAD-VFO'
    UNION ALL SELECT 202612171600000278, 'GAD_FORKLIFT_OPERATION', 'vfo_seq', '叉车运行记录号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_VEHICLE_MAINTENANCE', 'GAD_VEHICLE_EXPENSE',
                             'GAD_VEHICLE_VIOLATION', 'GAD_VEHICLE_ACCIDENT',
                             'GAD_VEHICLE_EXCEPTION', 'GAD_FORKLIFT_OPERATION')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_VEHICLE_MAINTENANCE', 'GAD_VEHICLE_EXPENSE',
                               'GAD_VEHICLE_VIOLATION', 'GAD_VEHICLE_ACCIDENT',
                               'GAD_VEHICLE_EXCEPTION', 'GAD_FORKLIFT_OPERATION')) AS segments_added;
