-- ============================================================
-- GAD-08 车辆管理 批次3B（运营作业）：补发号规则（用车申请 / 派车单 / 车辆任务 / 车辆行程 / 计量记录 / 能源记录）
--   GAD_VEHICLE_APPLICATION 用车申请编号   GAD-VAP-XXXXXX
--   GAD_VEHICLE_DISPATCH    派车单编号     GAD-VDP-XXXXXX
--   GAD_VEHICLE_TASK        车辆任务编号   GAD-VTK-XXXXXX
--   GAD_VEHICLE_TRIP        车辆行程编号   GAD-VTR-XXXXXX
--   GAD_VEHICLE_METER       车辆计量记录编号 GAD-VMR-XXXXXX
--   GAD_VEHICLE_ENERGY      车辆能源记录编号 GAD-VEN-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_VEHICLE_APPLICATION', 'GAD_VEHICLE_DISPATCH',
--                           'GAD_VEHICLE_TASK', 'GAD_VEHICLE_TRIP',
--                           'GAD_VEHICLE_METER', 'GAD_VEHICLE_ENERGY');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_VEHICLE_APPLICATION', 'GAD_VEHICLE_DISPATCH',
--                         'GAD_VEHICLE_TASK', 'GAD_VEHICLE_TRIP',
--                         'GAD_VEHICLE_METER', 'GAD_VEHICLE_ENERGY');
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
    SELECT 202612171600000038 AS id, 'GAD_VEHICLE_APPLICATION' AS rule_code,
           'GAD用车申请编号' AS rule_name, 'GAD_VEHICLE_APPLICATION' AS business_type,
           'GAD-VAP-XXXXXX（GAD-08 公务用车申请）' AS remark
    UNION ALL SELECT 202612171600000039, 'GAD_VEHICLE_DISPATCH',
           'GAD派车单编号', 'GAD_VEHICLE_DISPATCH',
           'GAD-VDP-XXXXXX（GAD-08 车辆派车单）'
    UNION ALL SELECT 202612171600000040, 'GAD_VEHICLE_TASK',
           'GAD车辆任务编号', 'GAD_VEHICLE_TASK',
           'GAD-VTK-XXXXXX（GAD-08 车辆任务）'
    UNION ALL SELECT 202612171600000041, 'GAD_VEHICLE_TRIP',
           'GAD车辆行程编号', 'GAD_VEHICLE_TRIP',
           'GAD-VTR-XXXXXX（GAD-08 车辆行程）'
    UNION ALL SELECT 202612171600000042, 'GAD_VEHICLE_METER',
           'GAD车辆计量记录编号', 'GAD_VEHICLE_METER',
           'GAD-VMR-XXXXXX（GAD-08 车辆计量记录）'
    UNION ALL SELECT 202612171600000043, 'GAD_VEHICLE_ENERGY',
           'GAD车辆能源记录编号', 'GAD_VEHICLE_ENERGY',
           'GAD-VEN-XXXXXX（GAD-08 车辆能源补给记录）'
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
    SELECT 202612171600000255 AS id, 'GAD_VEHICLE_APPLICATION' AS rule_code,
           'vap_prefix' AS segment_code, '用车申请编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-VAP' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-VAP' AS remark
    UNION ALL SELECT 202612171600000256, 'GAD_VEHICLE_APPLICATION', 'vap_seq', '用车申请编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000257, 'GAD_VEHICLE_DISPATCH', 'vdp_prefix', '派车单编号前缀',
           'FIXED', 'GAD-VDP', 1, '固定前缀 GAD-VDP'
    UNION ALL SELECT 202612171600000258, 'GAD_VEHICLE_DISPATCH', 'vdp_seq', '派车单编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000259, 'GAD_VEHICLE_TASK', 'vtk_prefix', '车辆任务编号前缀',
           'FIXED', 'GAD-VTK', 1, '固定前缀 GAD-VTK'
    UNION ALL SELECT 202612171600000260, 'GAD_VEHICLE_TASK', 'vtk_seq', '车辆任务编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000261, 'GAD_VEHICLE_TRIP', 'vtr_prefix', '车辆行程编号前缀',
           'FIXED', 'GAD-VTR', 1, '固定前缀 GAD-VTR'
    UNION ALL SELECT 202612171600000262, 'GAD_VEHICLE_TRIP', 'vtr_seq', '车辆行程编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000263, 'GAD_VEHICLE_METER', 'vmr_prefix', '计量记录编号前缀',
           'FIXED', 'GAD-VMR', 1, '固定前缀 GAD-VMR'
    UNION ALL SELECT 202612171600000264, 'GAD_VEHICLE_METER', 'vmr_seq', '计量记录编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000265, 'GAD_VEHICLE_ENERGY', 'ven_prefix', '能源记录编号前缀',
           'FIXED', 'GAD-VEN', 1, '固定前缀 GAD-VEN'
    UNION ALL SELECT 202612171600000266, 'GAD_VEHICLE_ENERGY', 'ven_seq', '能源记录编号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_VEHICLE_APPLICATION', 'GAD_VEHICLE_DISPATCH',
                             'GAD_VEHICLE_TASK', 'GAD_VEHICLE_TRIP',
                             'GAD_VEHICLE_METER', 'GAD_VEHICLE_ENERGY')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_VEHICLE_APPLICATION', 'GAD_VEHICLE_DISPATCH',
                               'GAD_VEHICLE_TASK', 'GAD_VEHICLE_TRIP',
                               'GAD_VEHICLE_METER', 'GAD_VEHICLE_ENERGY')) AS segments_added;
