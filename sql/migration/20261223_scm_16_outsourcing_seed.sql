-- ============================================================================
-- 20261223_scm_16_outsourcing_seed.sql
-- BORY SCM G16 供应商委外协同域初始化数据
--   1) sys_number_rule 编码规则（3 项，每项 5 片段）
--      - SCM_OUTSOURCING_ORDER（SCM-OO）
--      - SCM_OUTSOURCING_PROGRESS（SCM-OP）
--      - SCM_OUTSOURCING_MATERIAL_FEEDBACK（SCM-OF）
--   2) sys_menu 供应商委外协同权限按钮（7 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000050, 202612231100000051, 202612231100000052);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000050, 202612231100000051, 202612231100000052);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:outsourcing:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:outsourcing:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000050, 'SCM_OUTSOURCING_ORDER', 'SCM供应商委外订单协同编码', 'SCM_OUTSOURCING_ORDER', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-OO+yyyyMM+6位月流水（如 SCM-OO-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_OUTSOURCING_ORDER');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100005001 AS id, 'SCM_OUTSOURCING_ORDER' AS rule_code, 'prefix' AS segment_code, '委外订单协同编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-OO' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-OO' AS remark
    UNION ALL SELECT 202612231100005002, 'SCM_OUTSOURCING_ORDER', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100005003, 'SCM_OUTSOURCING_ORDER', 'date', '委外订单协同编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100005004, 'SCM_OUTSOURCING_ORDER', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100005005, 'SCM_OUTSOURCING_ORDER', 'seq', '委外订单协同编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000051, 'SCM_OUTSOURCING_PROGRESS', 'SCM供应商委外进度反馈编码', 'SCM_OUTSOURCING_PROGRESS', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-OP+yyyyMM+6位月流水（如 SCM-OP-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_OUTSOURCING_PROGRESS');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100005101 AS id, 'SCM_OUTSOURCING_PROGRESS' AS rule_code, 'prefix' AS segment_code, '委外进度反馈编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-OP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-OP' AS remark
    UNION ALL SELECT 202612231100005102, 'SCM_OUTSOURCING_PROGRESS', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100005103, 'SCM_OUTSOURCING_PROGRESS', 'date', '委外进度反馈编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100005104, 'SCM_OUTSOURCING_PROGRESS', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100005105, 'SCM_OUTSOURCING_PROGRESS', 'seq', '委外进度反馈编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000052, 'SCM_OUTSOURCING_MATERIAL_FEEDBACK', 'SCM供应商委外物料反馈编码', 'SCM_OUTSOURCING_MATERIAL_FEEDBACK', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-OF+yyyyMM+6位月流水（如 SCM-OF-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_OUTSOURCING_MATERIAL_FEEDBACK');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100005201 AS id, 'SCM_OUTSOURCING_MATERIAL_FEEDBACK' AS rule_code, 'prefix' AS segment_code, '委外物料反馈编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-OF' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-OF' AS remark
    UNION ALL SELECT 202612231100005202, 'SCM_OUTSOURCING_MATERIAL_FEEDBACK', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100005203, 'SCM_OUTSOURCING_MATERIAL_FEEDBACK', 'date', '委外物料反馈编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100005204, 'SCM_OUTSOURCING_MATERIAL_FEEDBACK', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100005205, 'SCM_OUTSOURCING_MATERIAL_FEEDBACK', 'seq', '委外物料反馈编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 供应商委外协同权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外订单列表', m.`menu_id`, 208, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外订单查询', m.`menu_id`, 209, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外订单同步', m.`menu_id`, 210, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:sync', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:sync')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外进度反馈', m.`menu_id`, 211, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:progress', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:progress')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外进度审核', m.`menu_id`, 212, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:progress:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:progress:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外物料反馈', m.`menu_id`, 213, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:material', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:material')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商委外MES任务关联', m.`menu_id`, 214, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:outsourcing:task', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:outsourcing:task')
LIMIT 1;
