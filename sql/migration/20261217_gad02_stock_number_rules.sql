-- ============================================================
-- GAD-02 行政零星采购 批次0：补库存作业单据发号规则
--   GAD_STOCK_TRANSFER  调拨单号 GAD-TF-XXXXXX
--   GAD_STOCK_COUNT     盘点单号 GAD-CT-XXXXXX
--   GAD_STOCK_FREEZE    冻结单号 GAD-FZ-XXXXXX
--   GAD_STOCK_SCRAP     报废单号 GAD-SC-XXXXXX
--   GAD_STOCK_WARNING   预警单号 GAD-WN-XXXXXX
--   GAD_STOCK_REVERSAL  冲销单号 GAD-RV-XXXXXX
--
-- 幂等：按 rule_code / 号段主键判存在，重复执行只跳过。
-- 回滚（仅回滚本批）：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id
--     WHERE r.rule_code IN ('GAD_STOCK_TRANSFER','GAD_STOCK_COUNT','GAD_STOCK_FREEZE',
--                           'GAD_STOCK_SCRAP','GAD_STOCK_WARNING','GAD_STOCK_REVERSAL');
--   DELETE FROM sys_number_rule WHERE rule_code IN ('GAD_STOCK_TRANSFER','GAD_STOCK_COUNT',
--     'GAD_STOCK_FREEZE','GAD_STOCK_SCRAP','GAD_STOCK_WARNING','GAD_STOCK_REVERSAL');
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
    SELECT 202612171600000021 AS id, 'GAD_STOCK_TRANSFER' AS rule_code,
           'GAD库存调拨单号' AS rule_name, 'GAD_STOCK_TRANSFER' AS business_type,
           'GAD-TF-XXXXXX（02.2.4 库存调拨）' AS remark
    UNION ALL SELECT 202612171600000022, 'GAD_STOCK_COUNT', 'GAD库存盘点单号', 'GAD_STOCK_COUNT',
           'GAD-CT-XXXXXX（02.2.5 库存盘点）'
    UNION ALL SELECT 202612171600000023, 'GAD_STOCK_FREEZE', 'GAD库存冻结单号', 'GAD_STOCK_FREEZE',
           'GAD-FZ-XXXXXX（02.2.6 库存冻结）'
    UNION ALL SELECT 202612171600000024, 'GAD_STOCK_SCRAP', 'GAD库存报废单号', 'GAD_STOCK_SCRAP',
           'GAD-SC-XXXXXX（02.2.6 库存报废）'
    UNION ALL SELECT 202612171600000025, 'GAD_STOCK_WARNING', 'GAD库存预警单号', 'GAD_STOCK_WARNING',
           'GAD-WN-XXXXXX（02.2.7 补货预警）'
    UNION ALL SELECT 202612171600000026, 'GAD_STOCK_REVERSAL', 'GAD库存冲销单号', 'GAD_STOCK_REVERSAL',
           'GAD-RV-XXXXXX（02.2.7 业务冲销）'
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
    SELECT 202612171600000221 AS id, 'GAD_STOCK_TRANSFER' AS rule_code,
           'tf_prefix' AS segment_code, '调拨单前缀' AS segment_name,
           'FIXED' AS segment_type, 'GAD-TF' AS segment_value, 1 AS segment_order,
           '固定前缀 GAD-TF' AS remark
    UNION ALL SELECT 202612171600000222, 'GAD_STOCK_TRANSFER', 'tf_seq', '调拨单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000223, 'GAD_STOCK_COUNT', 'ct_prefix', '盘点单前缀',
           'FIXED', 'GAD-CT', 1, '固定前缀 GAD-CT'
    UNION ALL SELECT 202612171600000224, 'GAD_STOCK_COUNT', 'ct_seq', '盘点单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000225, 'GAD_STOCK_FREEZE', 'fz_prefix', '冻结单前缀',
           'FIXED', 'GAD-FZ', 1, '固定前缀 GAD-FZ'
    UNION ALL SELECT 202612171600000226, 'GAD_STOCK_FREEZE', 'fz_seq', '冻结单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000227, 'GAD_STOCK_SCRAP', 'sc_prefix', '报废单前缀',
           'FIXED', 'GAD-SC', 1, '固定前缀 GAD-SC'
    UNION ALL SELECT 202612171600000228, 'GAD_STOCK_SCRAP', 'sc_seq', '报废单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000229, 'GAD_STOCK_WARNING', 'wn_prefix', '预警单前缀',
           'FIXED', 'GAD-WN', 1, '固定前缀 GAD-WN'
    UNION ALL SELECT 202612171600000230, 'GAD_STOCK_WARNING', 'wn_seq', '预警单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
    UNION ALL SELECT 202612171600000231, 'GAD_STOCK_REVERSAL', 'rv_prefix', '冲销单前缀',
           'FIXED', 'GAD-RV', 1, '固定前缀 GAD-RV'
    UNION ALL SELECT 202612171600000232, 'GAD_STOCK_REVERSAL', 'rv_seq', '冲销单号序',
           'SEQUENCE', NULL, 2, '6 位顺序号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
);

SELECT (SELECT COUNT(*) FROM sys_number_rule
         WHERE rule_code IN ('GAD_STOCK_TRANSFER','GAD_STOCK_COUNT','GAD_STOCK_FREEZE',
                             'GAD_STOCK_SCRAP','GAD_STOCK_WARNING','GAD_STOCK_REVERSAL')) AS rules_added,
       (SELECT COUNT(*) FROM sys_number_rule_segment s
         JOIN sys_number_rule r ON r.id = s.rule_id
         WHERE r.rule_code IN ('GAD_STOCK_TRANSFER','GAD_STOCK_COUNT','GAD_STOCK_FREEZE',
                               'GAD_STOCK_SCRAP','GAD_STOCK_WARNING','GAD_STOCK_REVERSAL')) AS segments_added;
