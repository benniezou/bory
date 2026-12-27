-- 20261220_gad_seal_v21_number_rules.sql
-- ADM-09 V2.1 印章编号规则：
--   1) 新增 GAD_SEAL：ADM-SEAL- + 6 位流水（如 ADM-SEAL-000001）；
--   2) 更新 GAD_SEAL_APPLICATION 固定前缀 GAD-SA -> ADM-SA-（6 位流水，ADM-SA-000001）；
--   3) 更新 GAD_SEAL_USAGE 固定前缀 GAD-SU -> ADM-SU-（6 位流水，ADM-SU-000001）。
-- 编号只由编号引擎递增发号，业务层不可手工指定/修改，停用或作废后不复用。
-- 幂等：规则按 rule_code 判存在；片段按主键/rule_id+segment_code 判存在；前缀更新幂等。
-- 回滚：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id WHERE r.rule_code='GAD_SEAL';
--   DELETE FROM sys_number_rule WHERE rule_code='GAD_SEAL';
--   UPDATE sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id SET s.segment_value='GAD-SA' WHERE r.rule_code='GAD_SEAL_APPLICATION' AND s.segment_code='sa_prefix';
--   UPDATE sys_number_rule_segment s JOIN sys_number_rule r ON r.id=s.rule_id SET s.segment_value='GAD-SU' WHERE r.rule_code='GAD_SEAL_USAGE' AND s.segment_code='su_prefix';
SET NAMES utf8mb4;

-- ============ 1) 新增印章档案编号规则 GAD_SEAL ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202100000901, 'GAD_SEAL', 'GAD印章档案编号', 'GAD_SEAL', 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'ADM-SEAL-+6位流水（如 ADM-SEAL-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'GAD_SEAL'
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202100000911 AS id, 'GAD_SEAL' AS rule_code,
           'seal_prefix' AS segment_code, '印章档案编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'ADM-SEAL-' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 ADM-SEAL-' AS remark
    UNION ALL
    SELECT 202612202100000912, 'GAD_SEAL', 'seal_seq', '印章档案流水号',
           'SEQUENCE', NULL, NULL, 2, '6 位流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
)
AND NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code
);

-- ============ 2) 用印申请/实际用印前缀统一为 ADM- 口径 ============
UPDATE sys_number_rule_segment s
JOIN sys_number_rule r ON r.id = s.rule_id
SET s.segment_value = 'ADM-SA-'
WHERE r.rule_code = 'GAD_SEAL_APPLICATION'
  AND s.segment_code = 'sa_prefix'
  AND s.segment_type = 'FIXED'
  AND (s.segment_value IS NULL OR s.segment_value <> 'ADM-SA-');

UPDATE sys_number_rule_segment s
JOIN sys_number_rule r ON r.id = s.rule_id
SET s.segment_value = 'ADM-SU-'
WHERE r.rule_code = 'GAD_SEAL_USAGE'
  AND s.segment_code = 'su_prefix'
  AND s.segment_type = 'FIXED'
  AND (s.segment_value IS NULL OR s.segment_value <> 'ADM-SU-');

-- 兜底：若申请/用印规则片段缺失，补齐最小编码片段（不修改已有顺序）
INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT 202612202100000913, r.id, 'sa_prefix', '用印申请编号前缀', 'FIXED', 'ADM-SA-', NULL, 1, 1, '固定前缀 ADM-SA-', NOW()
FROM sys_number_rule r
WHERE r.rule_code = 'GAD_SEAL_APPLICATION'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = 202612202100000913)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'sa_prefix')
AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_type = 'FIXED');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT 202612202100000914, r.id, 'sa_seq', '用印申请流水号', 'SEQUENCE', NULL, NULL, 2, 1, '6 位流水号', NOW()
FROM sys_number_rule r
WHERE r.rule_code = 'GAD_SEAL_APPLICATION'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = 202612202100000914)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'sa_seq')
AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_type = 'SEQUENCE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT 202612202100000915, r.id, 'su_prefix', '实际用印编号前缀', 'FIXED', 'ADM-SU-', NULL, 1, 1, '固定前缀 ADM-SU-', NOW()
FROM sys_number_rule r
WHERE r.rule_code = 'GAD_SEAL_USAGE'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = 202612202100000915)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'su_prefix')
AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_type = 'FIXED');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT 202612202100000916, r.id, 'su_seq', '实际用印流水号', 'SEQUENCE', NULL, NULL, 2, 1, '6 位流水号', NOW()
FROM sys_number_rule r
WHERE r.rule_code = 'GAD_SEAL_USAGE'
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = 202612202100000916)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = 'su_seq')
AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_type = 'SEQUENCE');

-- ============ 3) 后置校验（只读） ============
SELECT r.rule_code, r.rule_name, r.reset_type, r.sequence_scope, r.sequence_length,
       s.segment_order, s.segment_type, s.segment_value, s.format_pattern
FROM sys_number_rule r
JOIN sys_number_rule_segment s ON s.rule_id = r.id AND s.enabled = 1
WHERE r.rule_code IN ('GAD_SEAL', 'GAD_SEAL_APPLICATION', 'GAD_SEAL_USAGE')
ORDER BY r.rule_code, s.segment_order;
