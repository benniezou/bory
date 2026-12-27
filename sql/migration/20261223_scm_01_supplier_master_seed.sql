-- ============================================================================
-- 20261223_scm_01_supplier_master_seed.sql
-- BORY SCM G01 供应商基础域初始化数据
--   1) scm_supplier_category      分类字典（主体性质 6 项 + 合作业务范围 6 项）
--   2) scm_supplier_contact_type  联系人职责字典（7 项）
--   3) sys_number_rule            编码规则 SCM_SUPPLIER / SCM_CONTACT（各 5 片段）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN (202612231100000001, 202612231100000002);
--   DELETE FROM sys_number_rule WHERE id IN (202612231100000001, 202612231100000002);
--   DELETE FROM scm_supplier_contact_type WHERE id BETWEEN 202612231000000101 AND 202612231000000107;
--   DELETE FROM scm_supplier_category WHERE id BETWEEN 202612231000000001 AND 202612231000000012;
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 供应商分类字典 ----------
INSERT INTO scm_supplier_category
    (id, category_code, category_name, category_dimension, parent_id, description, sort_order, status, created_at)
SELECT t.id, t.category_code, t.category_name, t.category_dimension, NULL, t.description, t.sort_order, 'ACTIVE', NOW(3)
FROM (
    SELECT 202612231000000001 AS id, 'MANUFACTURER' AS category_code, '制造商' AS category_name,
           'SUBJECT_NATURE' AS category_dimension, '具备生产制造能力的主体' AS description, 1 AS sort_order
    UNION ALL SELECT 202612231000000002, 'TRADER', '贸易商', 'SUBJECT_NATURE', '贸易/流通主体', 2
    UNION ALL SELECT 202612231000000003, 'BRAND_OWNER', '品牌方', 'SUBJECT_NATURE', '拥有品牌及授权体系的主体', 3
    UNION ALL SELECT 202612231000000004, 'AUTHORIZED_AGENT', '授权代理', 'SUBJECT_NATURE', '取得授权的代理主体', 4
    UNION ALL SELECT 202612231000000005, 'SERVICE_PROVIDER', '服务商', 'SUBJECT_NATURE', '提供各类服务的主体', 5
    UNION ALL SELECT 202612231000000006, 'OTHER', '其他', 'SUBJECT_NATURE', '其他主体性质', 6
    UNION ALL SELECT 202612231000000007, 'MATERIAL_SUPPLY', '物料供应', 'BUSINESS_SCOPE', '生产物料供应合作范围', 1
    UNION ALL SELECT 202612231000000008, 'OUTSOURCING', '委外加工', 'BUSINESS_SCOPE', '委外加工合作范围', 2
    UNION ALL SELECT 202612231000000009, 'LOGISTICS', '物流服务', 'BUSINESS_SCOPE', '物流运输服务范围', 3
    UNION ALL SELECT 202612231000000010, 'EQUIPMENT', '设备供应', 'BUSINESS_SCOPE', '设备及备件供应范围', 4
    UNION ALL SELECT 202612231000000011, 'MAINTENANCE', '维保服务', 'BUSINESS_SCOPE', '设备设施维保服务范围', 5
    UNION ALL SELECT 202612231000000012, 'GENERAL_SERVICE', '综合服务', 'BUSINESS_SCOPE', '综合类服务合作范围', 6
) t
WHERE NOT EXISTS (SELECT 1 FROM scm_supplier_category c WHERE c.id = t.id)
  AND NOT EXISTS (
      SELECT 1 FROM scm_supplier_category c
      WHERE c.category_dimension = t.category_dimension AND c.category_code = t.category_code
  );

-- ---------- 2) 联系人职责字典 ----------
INSERT INTO scm_supplier_contact_type
    (id, type_code, type_name, description, sort_order, status, created_at)
SELECT t.id, t.type_code, t.type_name, t.description, t.sort_order, 'ACTIVE', NOW(3)
FROM (
    SELECT 202612231000000101 AS id, 'BUSINESS' AS type_code, '商务' AS type_name, '商务合作联系人' AS description, 1 AS sort_order
    UNION ALL SELECT 202612231000000102, 'SALES', '销售', '销售业务联系人', 2
    UNION ALL SELECT 202612231000000103, 'PURCHASING', '采购', '采购业务联系人', 3
    UNION ALL SELECT 202612231000000104, 'FINANCE', '财务', '财务对账/银行账户联系人', 4
    UNION ALL SELECT 202612231000000105, 'QUALITY', '质量', '质量与异常处理联系人', 5
    UNION ALL SELECT 202612231000000106, 'LOGISTICS', '物流', '交付与物流联系人', 6
    UNION ALL SELECT 202612231000000107, 'EMERGENCY', '紧急联系人', '紧急事项联系人', 7
) t
WHERE NOT EXISTS (SELECT 1 FROM scm_supplier_contact_type ct WHERE ct.id = t.id)
  AND NOT EXISTS (SELECT 1 FROM scm_supplier_contact_type ct WHERE ct.type_code = t.type_code);

-- ---------- 3) 业务编码规则：SCM_SUPPLIER ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000001, 'SCM_SUPPLIER', 'SCM供应商编码', 'SCM_SUPPLIER', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SP+yyyyMM+6位月流水（如 SCM-SP-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000101 AS id, 'SCM_SUPPLIER' AS rule_code, 'prefix' AS segment_code, '供应商编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-SP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-SP' AS remark
    UNION ALL SELECT 202612231100000102, 'SCM_SUPPLIER', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000103, 'SCM_SUPPLIER', 'date', '供应商编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000104, 'SCM_SUPPLIER', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000105, 'SCM_SUPPLIER', 'seq', '供应商编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 4) 业务编码规则：SCM_CONTACT ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000002, 'SCM_CONTACT', 'SCM联系人编码', 'SCM_CONTACT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-CT+yyyyMM+6位月流水（如 SCM-CT-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_CONTACT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000201 AS id, 'SCM_CONTACT' AS rule_code, 'prefix' AS segment_code, '联系人编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-CT' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-CT' AS remark
    UNION ALL SELECT 202612231100000202, 'SCM_CONTACT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000203, 'SCM_CONTACT', 'date', '联系人编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000204, 'SCM_CONTACT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000205, 'SCM_CONTACT', 'seq', '联系人编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);
