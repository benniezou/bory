-- ============================================================
-- GAD-06 宿舍管理 批次6B：补发号规则（住宿申请 / 入住分配 / 入住交接 / 调宿 / 退宿单号）
--   GAD_DORM_APPLICATION   GAD住宿申请单号   GAD-DAXXXXXX
--   GAD_DORM_ALLOCATION    GAD入住分配单号   GAD-DALXXXXXX
--   GAD_DORM_HANDOVER      GAD入住交接单号   GAD-DHXXXXXX
--   GAD_DORM_TRANSFER      GAD调宿单号       GAD-DTXXXXXX
--   GAD_DORM_CHECKOUT      GAD退宿申请单号   GAD-DCXXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_DORM_APPLICATION','GAD_DORM_ALLOCATION','GAD_DORM_HANDOVER',
--                           'GAD_DORM_TRANSFER','GAD_DORM_CHECKOUT');
--   DELETE FROM sys_number_rule
--     WHERE rule_code IN ('GAD_DORM_APPLICATION','GAD_DORM_ALLOCATION','GAD_DORM_HANDOVER',
--                         'GAD_DORM_TRANSFER','GAD_DORM_CHECKOUT');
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
    SELECT 202612171600000074 AS id, 'GAD_DORM_APPLICATION' AS rule_code,
           'GAD住宿申请单号' AS rule_name, 'GAD_DORM_APPLICATION' AS business_type,
           'GAD-DAXXXXXX（GAD-06 住宿申请单号，创建申请时发号，不回收）' AS remark
    UNION ALL SELECT 202612171600000075, 'GAD_DORM_ALLOCATION',
           'GAD入住分配单号', 'GAD_DORM_ALLOCATION',
           'GAD-DALXXXXXX（GAD-06 入住分配单号，创建分配时发号，不回收）'
    UNION ALL SELECT 202612171600000076, 'GAD_DORM_HANDOVER',
           'GAD入住交接单号', 'GAD_DORM_HANDOVER',
           'GAD-DHXXXXXX（GAD-06 入住交接单号，创建交接时发号，不回收）'
    UNION ALL SELECT 202612171600000077, 'GAD_DORM_TRANSFER',
           'GAD调宿单号', 'GAD_DORM_TRANSFER',
           'GAD-DTXXXXXX（GAD-06 调宿单号，创建调宿申请时发号，不回收）'
    UNION ALL SELECT 202612171600000078, 'GAD_DORM_CHECKOUT',
           'GAD退宿申请单号', 'GAD_DORM_CHECKOUT',
           'GAD-DCXXXXXX（GAD-06 退宿申请单号，创建退宿申请时发号，不回收）'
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
    SELECT 202612171600000327 AS id, 'GAD_DORM_APPLICATION' AS rule_code,
           'da_prefix' AS segment_code, '住宿申请单号前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-DA' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-DA' AS remark
    UNION ALL SELECT 202612171600000328, 'GAD_DORM_APPLICATION', 'da_seq', '住宿申请单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000329, 'GAD_DORM_ALLOCATION',
           'dal_prefix', '入住分配单号前缀', 'FIXED', 'GAD-DAL', 1, '固定前缀 GAD-DAL'
    UNION ALL SELECT 202612171600000330, 'GAD_DORM_ALLOCATION',
           'dal_seq', '入住分配单号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000331, 'GAD_DORM_HANDOVER',
           'dh_prefix', '入住交接单号前缀', 'FIXED', 'GAD-DH', 1, '固定前缀 GAD-DH'
    UNION ALL SELECT 202612171600000332, 'GAD_DORM_HANDOVER',
           'dh_seq', '入住交接单号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000333, 'GAD_DORM_TRANSFER',
           'dt_prefix', '调宿单号前缀', 'FIXED', 'GAD-DT', 1, '固定前缀 GAD-DT'
    UNION ALL SELECT 202612171600000334, 'GAD_DORM_TRANSFER',
           'dt_seq', '调宿单号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000335, 'GAD_DORM_CHECKOUT',
           'dc_prefix', '退宿申请单号前缀', 'FIXED', 'GAD-DC', 1, '固定前缀 GAD-DC'
    UNION ALL SELECT 202612171600000336, 'GAD_DORM_CHECKOUT',
           'dc_seq', '退宿申请单号序', 'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_DORM_APPLICATION','GAD_DORM_ALLOCATION','GAD_DORM_HANDOVER',
                             'GAD_DORM_TRANSFER','GAD_DORM_CHECKOUT')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_DORM_APPLICATION','GAD_DORM_ALLOCATION','GAD_DORM_HANDOVER',
                               'GAD_DORM_TRANSFER','GAD_DORM_CHECKOUT')) AS segments_added;
