-- 20261220_gad_inspection_item_code_rule.sql
-- 行政巡检（GAD-09）：巡检项目编码改为统一编号引擎自动生成：
--   XJBX + yyyyMMdd + 4 位日流水（如 XJBX202612200001），按日重置。
-- 幂等：规则按 rule_code 判存在；号段按主键与 rule_id+segment_code 判存在。
-- 回滚：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id WHERE r.rule_code = 'GAD_INSPECTION_ITEM';
--   DELETE FROM sys_number_rule WHERE rule_code = 'GAD_INSPECTION_ITEM';
SET NAMES utf8mb4;

-- ============ 巡检项目编码规则 GAD_INSPECTION_ITEM ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612201700000101, 'GAD_INSPECTION_ITEM', 'GAD行政巡检项目编号', 'GAD_INSPECTION_ITEM', 1, 100, NULL,
       'DAILY', 'GLOBAL', NULL, 1, 1, 4,
       NULL, 'EXPAND', NULL, NULL, 1, 'XJBX+yyyyMMdd+4位日流水（如 XJBX202612200001）',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'GAD_INSPECTION_ITEM'
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612201700000301 AS id, 'GAD_INSPECTION_ITEM' AS rule_code,
           'xjbx_prefix' AS segment_code, '行政巡检项目编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'XJBX' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 XJBX' AS remark
    UNION ALL
    SELECT 202612201700000302, 'GAD_INSPECTION_ITEM', 'xjbx_date', '行政巡检项目编号日期',
           'DATE', NULL, 'yyyyMMdd', 2, '日期 yyyyMMdd'
    UNION ALL
    SELECT 202612201700000303, 'GAD_INSPECTION_ITEM', 'xjbx_seq', '行政巡检项目编号日流水',
           'SEQUENCE', NULL, NULL, 3, '4 位日流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
)
AND NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code
);

-- ============ 后置校验（只读） ============
-- 预期：rule_cnt=1，segment_cnt=3。
SELECT 'gad_inspection_item_rule' AS chk, COUNT(*) AS cnt
  FROM sys_number_rule
  WHERE rule_code = 'GAD_INSPECTION_ITEM'
UNION ALL
SELECT 'gad_inspection_item_rule_segments', COUNT(*)
  FROM sys_number_rule_segment s
  JOIN sys_number_rule r ON r.id = s.rule_id
  WHERE r.rule_code = 'GAD_INSPECTION_ITEM';
