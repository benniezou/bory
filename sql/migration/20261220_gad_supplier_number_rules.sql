-- 20261220_gad_supplier_number_rules.sql
-- GAD 行政管理 - 供应商档案编号规则：
--   新增 GAD_SUPPLIER：ADM-SUP- + 6 位流水（如 ADM-SUP-000001）；
--   编号只由编号引擎递增发号，业务层不可手工指定/修改，删除后不复用。
-- 幂等：规则按 rule_code 判存在；片段按主键/rule_id+segment_code 判存在。
-- 回滚：
--   DELETE s FROM sys_number_rule_segment s JOIN sys_number_rule r ON r.id = s.rule_id WHERE r.rule_code = 'GAD_SUPPLIER';
--   DELETE FROM sys_number_rule WHERE rule_code = 'GAD_SUPPLIER';
SET NAMES utf8mb4;

-- ============ 1) 新增供应商档案编号规则 GAD_SUPPLIER ============
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612202200000901, 'GAD_SUPPLIER', 'GAD供应商档案编号', 'GAD_SUPPLIER', 1, 100, NULL,
       'NEVER', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'ADM-SUP-+6位流水（如 ADM-SUP-000001），自动生成不可修改',
       'admin', NOW(), 'admin', NOW(), '0'
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'GAD_SUPPLIER'
);

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW()
FROM (
    SELECT 202612202200000911 AS id, 'GAD_SUPPLIER' AS rule_code,
           'supplier_prefix' AS segment_code, '供应商档案编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'ADM-SUP-' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 ADM-SUP-' AS remark
    UNION ALL
    SELECT 202612202200000912, 'GAD_SUPPLIER', 'supplier_seq', '供应商档案流水号',
           'SEQUENCE', NULL, NULL, 2, '6 位流水号'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id
)
AND NOT EXISTS (
    SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code
);

-- ============ 2) 后置校验（只读） ============
SELECT r.id, r.rule_code, r.rule_name, r.reset_type, r.sequence_scope, r.sequence_length,
       s.segment_order, s.segment_type, s.segment_value, s.format_pattern
FROM sys_number_rule r
JOIN sys_number_rule_segment s ON s.rule_id = r.id AND s.enabled = 1
WHERE r.rule_code = 'GAD_SUPPLIER'
ORDER BY s.segment_order;
