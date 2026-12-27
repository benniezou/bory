-- ============================================================================
-- 20261223_scm_03_supplier_source_seed.sql
-- BORY SCM G03 生产来源主体及生产地点域初始化数据
--   1) sys_number_rule 编码规则 SCM_SUPPLIER_SOURCE / SCM_SOURCE_SITE（各 5 片段）
--   2) sys_menu 来源主体/来源关系/生产地点权限按钮（12 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN (202612231100000004, 202612231100000005);
--   DELETE FROM sys_number_rule WHERE id IN (202612231100000004, 202612231100000005);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms IN (
--     'supplier:source:list','supplier:source:query','supplier:source:add','supplier:source:edit',
--     'supplier:source:rel:list','supplier:source:rel:query','supplier:source:rel:add','supplier:source:rel:edit',
--     'supplier:source:site:list','supplier:source:site:query','supplier:source:site:add','supplier:source:site:edit'));
--   DELETE FROM sys_menu WHERE perms IN (
--     'supplier:source:list','supplier:source:query','supplier:source:add','supplier:source:edit',
--     'supplier:source:rel:list','supplier:source:rel:query','supplier:source:rel:add','supplier:source:rel:edit',
--     'supplier:source:site:list','supplier:source:site:query','supplier:source:site:add','supplier:source:site:edit');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则：SCM_SUPPLIER_SOURCE ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000004, 'SCM_SUPPLIER_SOURCE', 'SCM生产来源主体编码', 'SCM_SUPPLIER_SOURCE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SRC+yyyyMM+6位月流水（如 SCM-SRC-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_SOURCE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000401 AS id, 'SCM_SUPPLIER_SOURCE' AS rule_code, 'prefix' AS segment_code, '来源主体编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-SRC' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-SRC' AS remark
    UNION ALL SELECT 202612231100000402, 'SCM_SUPPLIER_SOURCE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000403, 'SCM_SUPPLIER_SOURCE', 'date', '来源主体编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000404, 'SCM_SUPPLIER_SOURCE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000405, 'SCM_SUPPLIER_SOURCE', 'seq', '来源主体编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 业务编码规则：SCM_SOURCE_SITE ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000005, 'SCM_SOURCE_SITE', 'SCM生产地点编码', 'SCM_SOURCE_SITE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SS+yyyyMM+6位月流水（如 SCM-SS-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SOURCE_SITE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000501 AS id, 'SCM_SOURCE_SITE' AS rule_code, 'prefix' AS segment_code, '生产地点编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-SS' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-SS' AS remark
    UNION ALL SELECT 202612231100000502, 'SCM_SOURCE_SITE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000503, 'SCM_SOURCE_SITE', 'date', '生产地点编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000504, 'SCM_SOURCE_SITE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000505, 'SCM_SOURCE_SITE', 'seq', '生产地点编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 3) 生产来源主体权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产来源列表', m.`menu_id`, 21, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产来源查询', m.`menu_id`, 22, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产来源新增', m.`menu_id`, 23, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产来源修改', m.`menu_id`, 24, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:edit')
LIMIT 1;

-- ---------- 4) 供应商生产来源关系权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '来源关系列表', m.`menu_id`, 25, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:rel:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:rel:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '来源关系查询', m.`menu_id`, 26, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:rel:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:rel:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '来源关系新增', m.`menu_id`, 27, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:rel:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:rel:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '来源关系修改', m.`menu_id`, 28, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:rel:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:rel:edit')
LIMIT 1;

-- ---------- 5) 生产地点权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产地点列表', m.`menu_id`, 29, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:site:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:site:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产地点查询', m.`menu_id`, 30, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:site:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:site:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产地点新增', m.`menu_id`, 31, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:site:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:site:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '生产地点修改', m.`menu_id`, 32, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:source:site:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:source:site:edit')
LIMIT 1;
