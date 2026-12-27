-- ============================================================================
-- 20261223_scm_15_supplier_quality_seed.sql
-- BORY SCM G15 供应商外部质量协同域初始化数据
--   1) sys_number_rule 编码规则（3 项，每项 5 片段）
--      - SCM_SUPPLIER_QUALITY_ISSUE（SCM-QI）
--      - SCM_SUPPLIER_QUALITY_RESPONSE（SCM-QR）
--      - SCM_SUPPLIER_QUALITY_ACTION（SCM-QA）
--   2) sys_menu 供应商质量协同权限按钮（6 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000047, 202612231100000048, 202612231100000049);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000047, 202612231100000048, 202612231100000049);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:quality:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:quality:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000047, 'SCM_SUPPLIER_QUALITY_ISSUE', 'SCM供应商质量问题编码', 'SCM_SUPPLIER_QUALITY_ISSUE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-QI+yyyyMM+6位月流水（如 SCM-QI-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_QUALITY_ISSUE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004701 AS id, 'SCM_SUPPLIER_QUALITY_ISSUE' AS rule_code, 'prefix' AS segment_code, '质量问题编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-QI' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-QI' AS remark
    UNION ALL SELECT 202612231100004702, 'SCM_SUPPLIER_QUALITY_ISSUE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004703, 'SCM_SUPPLIER_QUALITY_ISSUE', 'date', '质量问题编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004704, 'SCM_SUPPLIER_QUALITY_ISSUE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004705, 'SCM_SUPPLIER_QUALITY_ISSUE', 'seq', '质量问题编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000048, 'SCM_SUPPLIER_QUALITY_RESPONSE', 'SCM供应商质量响应编码', 'SCM_SUPPLIER_QUALITY_RESPONSE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-QR+yyyyMM+6位月流水（如 SCM-QR-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_QUALITY_RESPONSE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004801 AS id, 'SCM_SUPPLIER_QUALITY_RESPONSE' AS rule_code, 'prefix' AS segment_code, '质量响应编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-QR' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-QR' AS remark
    UNION ALL SELECT 202612231100004802, 'SCM_SUPPLIER_QUALITY_RESPONSE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004803, 'SCM_SUPPLIER_QUALITY_RESPONSE', 'date', '质量响应编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004804, 'SCM_SUPPLIER_QUALITY_RESPONSE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004805, 'SCM_SUPPLIER_QUALITY_RESPONSE', 'seq', '质量响应编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000049, 'SCM_SUPPLIER_QUALITY_ACTION', 'SCM供应商质量改善措施编码', 'SCM_SUPPLIER_QUALITY_ACTION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-QA+yyyyMM+6位月流水（如 SCM-QA-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_QUALITY_ACTION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100004901 AS id, 'SCM_SUPPLIER_QUALITY_ACTION' AS rule_code, 'prefix' AS segment_code, '质量改善措施编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-QA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-QA' AS remark
    UNION ALL SELECT 202612231100004902, 'SCM_SUPPLIER_QUALITY_ACTION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100004903, 'SCM_SUPPLIER_QUALITY_ACTION', 'date', '质量改善措施编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100004904, 'SCM_SUPPLIER_QUALITY_ACTION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100004905, 'SCM_SUPPLIER_QUALITY_ACTION', 'seq', '质量改善措施编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 供应商质量协同权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商质量问题列表', m.`menu_id`, 202, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:quality:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:quality:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商质量问题查询', m.`menu_id`, 203, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:quality:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:quality:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商质量问题创建', m.`menu_id`, 204, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:quality:create', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:quality:create')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商质量响应提交', m.`menu_id`, 205, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:quality:response', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:quality:response')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商质量响应审核', m.`menu_id`, 206, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:quality:response:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:quality:response:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商质量改善措施', m.`menu_id`, 207, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:quality:action', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:quality:action')
LIMIT 1;
