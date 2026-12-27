-- ============================================================================
-- 20261223_scm_12_supplier_improvement_seed.sql
-- BORY SCM G12 供应商改善计划域初始化数据
--   1) sys_number_rule 编码规则
--      - SCM_SUPPLIER_IMPROVEMENT_PLAN（5 片段，前缀 SCM-IP）
--      - SCM_SUPPLIER_IMPROVEMENT_VERIFICATION（5 片段，前缀 SCM-IV）
--   2) sys_menu 供应商改善计划权限按钮（8 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000036, 202612231100000037);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000036, 202612231100000037);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:improvement:%');
--   DELETE FROM sys_menu WHERE perms LIKE 'supplier:improvement:%';
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000036, 'SCM_SUPPLIER_IMPROVEMENT_PLAN', 'SCM供应商改善计划编码', 'SCM_SUPPLIER_IMPROVEMENT_PLAN', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-IP+yyyyMM+6位月流水（如 SCM-IP-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_IMPROVEMENT_PLAN');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003601 AS id, 'SCM_SUPPLIER_IMPROVEMENT_PLAN' AS rule_code, 'prefix' AS segment_code, '改善计划编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-IP' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-IP' AS remark
    UNION ALL SELECT 202612231100003602, 'SCM_SUPPLIER_IMPROVEMENT_PLAN', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003603, 'SCM_SUPPLIER_IMPROVEMENT_PLAN', 'date', '改善计划编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003604, 'SCM_SUPPLIER_IMPROVEMENT_PLAN', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003605, 'SCM_SUPPLIER_IMPROVEMENT_PLAN', 'seq', '改善计划编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000037, 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION', 'SCM供应商改善验证编码', 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-IV+yyyyMM+6位月流水（如 SCM-IV-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100003701 AS id, 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION' AS rule_code, 'prefix' AS segment_code, '改善验证编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-IV' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-IV' AS remark
    UNION ALL SELECT 202612231100003702, 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100003703, 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION', 'date', '改善验证编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100003704, 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100003705, 'SCM_SUPPLIER_IMPROVEMENT_VERIFICATION', 'seq', '改善验证编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 供应商改善计划权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善计划列表', m.`menu_id`, 178, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:plan:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:plan:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善计划查询', m.`menu_id`, 179, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:plan:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:plan:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善计划新增', m.`menu_id`, 180, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:plan:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:plan:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善行动新增', m.`menu_id`, 181, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:action:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:action:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善行动提交', m.`menu_id`, 182, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:action:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:action:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善验证新增', m.`menu_id`, 183, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:verification:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:verification:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善计划关闭', m.`menu_id`, 184, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:plan:close', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:plan:close')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '改善计划取消', m.`menu_id`, 185, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:improvement:plan:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:improvement:plan:cancel')
LIMIT 1;
