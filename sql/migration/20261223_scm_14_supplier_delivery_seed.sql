-- ============================================================================
-- 20261223_scm_14_supplier_delivery_seed.sql
-- BORY SCM G14 供应商交付管理域初始化数据
--   1) sys_number_rule 编码规则（7 项，每项 5 片段）
--      - SCM_SUPPLIER_DELIVERY_PLAN（SCM-DP）
--      - SCM_SUPPLIER_DELIVERY_APPOINTMENT（SCM-DA）
--      - SCM_DELIVERY_RESERVATION（SCM-DRR）
--      - SCM_SUPPLIER_ASN（SCM-ASN）
--      - SCM_SUPPLIER_RECEIPT_FEEDBACK（SCM-RF）
--      - SCM_DELIVERY_RESOURCE（SCM-DR）
--      - SCM_DELIVERY_RESOURCE_CAPACITY（SCM-DRC）
--   2) sys_menu 供应商交付权限按钮（11 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000040, 202612231100000041, 202612231100000042,
--      202612231100000043, 202612231100000044, 202612231100000045,
--      202612231100000046);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000040, 202612231100000041, 202612231100000042,
--      202612231100000043, 202612231100000044, 202612231100000045,
--      202612231100000046);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:delivery:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:delivery:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000040, 'SCM_SUPPLIER_DELIVERY_PLAN', 'SCM供应商交付计划编码', 'SCM_SUPPLIER_DELIVERY_PLAN', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-DP+yyyyMM+6位月流水（如 SCM-DP-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_DELIVERY_PLAN');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004001 AS id, 'SCM_SUPPLIER_DELIVERY_PLAN' AS rule_code, 'prefix' AS segment_code, '交付计划编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-DP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-DP' AS remark
    UNION ALL SELECT 202612231100004002, 'SCM_SUPPLIER_DELIVERY_PLAN', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004003, 'SCM_SUPPLIER_DELIVERY_PLAN', 'date', '交付计划编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004004, 'SCM_SUPPLIER_DELIVERY_PLAN', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004005, 'SCM_SUPPLIER_DELIVERY_PLAN', 'seq', '交付计划编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000041, 'SCM_SUPPLIER_DELIVERY_APPOINTMENT', 'SCM供应商送货预约编码', 'SCM_SUPPLIER_DELIVERY_APPOINTMENT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-DA+yyyyMM+6位月流水（如 SCM-DA-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_DELIVERY_APPOINTMENT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004101 AS id, 'SCM_SUPPLIER_DELIVERY_APPOINTMENT' AS rule_code, 'prefix' AS segment_code, '送货预约编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-DA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-DA' AS remark
    UNION ALL SELECT 202612231100004102, 'SCM_SUPPLIER_DELIVERY_APPOINTMENT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004103, 'SCM_SUPPLIER_DELIVERY_APPOINTMENT', 'date', '送货预约编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004104, 'SCM_SUPPLIER_DELIVERY_APPOINTMENT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004105, 'SCM_SUPPLIER_DELIVERY_APPOINTMENT', 'seq', '送货预约编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000042, 'SCM_DELIVERY_RESERVATION', 'SCM收货资源占用编码', 'SCM_DELIVERY_RESERVATION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-DRR+yyyyMM+6位月流水（如 SCM-DRR-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_DELIVERY_RESERVATION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004201 AS id, 'SCM_DELIVERY_RESERVATION' AS rule_code, 'prefix' AS segment_code, '资源占用编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-DRR' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-DRR' AS remark
    UNION ALL SELECT 202612231100004202, 'SCM_DELIVERY_RESERVATION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004203, 'SCM_DELIVERY_RESERVATION', 'date', '资源占用编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004204, 'SCM_DELIVERY_RESERVATION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004205, 'SCM_DELIVERY_RESERVATION', 'seq', '资源占用编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000043, 'SCM_SUPPLIER_ASN', 'SCM供应商ASN编码', 'SCM_SUPPLIER_ASN', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-ASN+yyyyMM+6位月流水（如 SCM-ASN-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_ASN');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004301 AS id, 'SCM_SUPPLIER_ASN' AS rule_code, 'prefix' AS segment_code, 'ASN编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-ASN' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-ASN' AS remark
    UNION ALL SELECT 202612231100004302, 'SCM_SUPPLIER_ASN', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004303, 'SCM_SUPPLIER_ASN', 'date', 'ASN编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004304, 'SCM_SUPPLIER_ASN', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004305, 'SCM_SUPPLIER_ASN', 'seq', 'ASN编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000044, 'SCM_SUPPLIER_RECEIPT_FEEDBACK', 'SCM收货反馈编码', 'SCM_SUPPLIER_RECEIPT_FEEDBACK', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-RF+yyyyMM+6位月流水（如 SCM-RF-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_RECEIPT_FEEDBACK');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004401 AS id, 'SCM_SUPPLIER_RECEIPT_FEEDBACK' AS rule_code, 'prefix' AS segment_code, '收货反馈编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-RF' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-RF' AS remark
    UNION ALL SELECT 202612231100004402, 'SCM_SUPPLIER_RECEIPT_FEEDBACK', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004403, 'SCM_SUPPLIER_RECEIPT_FEEDBACK', 'date', '收货反馈编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004404, 'SCM_SUPPLIER_RECEIPT_FEEDBACK', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004405, 'SCM_SUPPLIER_RECEIPT_FEEDBACK', 'seq', '收货反馈编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000045, 'SCM_DELIVERY_RESOURCE', 'SCM收货资源编码', 'SCM_DELIVERY_RESOURCE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-DR+yyyyMM+6位月流水（如 SCM-DR-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_DELIVERY_RESOURCE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004501 AS id, 'SCM_DELIVERY_RESOURCE' AS rule_code, 'prefix' AS segment_code, '收货资源编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-DR' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-DR' AS remark
    UNION ALL SELECT 202612231100004502, 'SCM_DELIVERY_RESOURCE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004503, 'SCM_DELIVERY_RESOURCE', 'date', '收货资源编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004504, 'SCM_DELIVERY_RESOURCE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004505, 'SCM_DELIVERY_RESOURCE', 'seq', '收货资源编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000046, 'SCM_DELIVERY_RESOURCE_CAPACITY', 'SCM收货资源容量规则编码', 'SCM_DELIVERY_RESOURCE_CAPACITY', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-DRC+yyyyMM+6位月流水（如 SCM-DRC-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_DELIVERY_RESOURCE_CAPACITY');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004601 AS id, 'SCM_DELIVERY_RESOURCE_CAPACITY' AS rule_code, 'prefix' AS segment_code, '容量规则编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-DRC' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-DRC' AS remark
    UNION ALL SELECT 202612231100004602, 'SCM_DELIVERY_RESOURCE_CAPACITY', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004603, 'SCM_DELIVERY_RESOURCE_CAPACITY', 'date', '容量规则编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004604, 'SCM_DELIVERY_RESOURCE_CAPACITY', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004605, 'SCM_DELIVERY_RESOURCE_CAPACITY', 'seq', '容量规则编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 供应商交付权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商交付列表', m.`menu_id`, 191, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商交付查询', m.`menu_id`, 192, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商交付计划创建', m.`menu_id`, 193, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:plan:create', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:plan:create')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商交付计划版本', m.`menu_id`, 194, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:plan:version', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:plan:version')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商收货资源创建', m.`menu_id`, 195, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:resource:create', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:resource:create')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商送货预约创建', m.`menu_id`, 196, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:appointment:create', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:appointment:create')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商送货预约审核', m.`menu_id`, 197, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:appointment:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:appointment:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商ASN创建', m.`menu_id`, 198, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:asn:create', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:asn:create')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商ASN提交', m.`menu_id`, 199, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:asn:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:asn:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商ASN修订', m.`menu_id`, 200, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:asn:revise', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:asn:revise')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商收货反馈', m.`menu_id`, 201, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:delivery:receipt:feedback', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:delivery:receipt:feedback')
LIMIT 1;
