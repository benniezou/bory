-- ============================================================================
-- 20261223_scm_02_supplier_site_seed.sql
-- BORY SCM G02 供应商地点域初始化数据
--   1) sys_number_rule            编码规则 SCM_SUPPLIER_SITE（5 片段）
--   2) sys_menu                   地点权限按钮 supplier:site:list/query/add/edit
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id = 202612231100000003;
--   DELETE FROM sys_number_rule WHERE id = 202612231100000003;
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms IN ('supplier:site:list','supplier:site:query','supplier:site:add','supplier:site:edit'));
--   DELETE FROM sys_menu WHERE perms IN ('supplier:site:list','supplier:site:query','supplier:site:add','supplier:site:edit');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则：SCM_SUPPLIER_SITE ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000003, 'SCM_SUPPLIER_SITE', 'SCM供应商地点编码', 'SCM_SUPPLIER_SITE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-ST+yyyyMM+6位月流水（如 SCM-ST-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_SITE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000301 AS id, 'SCM_SUPPLIER_SITE' AS rule_code, 'prefix' AS segment_code, '地点编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-ST' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-ST' AS remark
    UNION ALL SELECT 202612231100000302, 'SCM_SUPPLIER_SITE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000303, 'SCM_SUPPLIER_SITE', 'date', '地点编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000304, 'SCM_SUPPLIER_SITE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000305, 'SCM_SUPPLIER_SITE', 'seq', '地点编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 供应商地点权限按钮（默认不写 sys_role_menu） ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '地点列表', m.`menu_id`, 17, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:site:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:site:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '地点查询', m.`menu_id`, 18, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:site:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:site:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '地点新增', m.`menu_id`, 19, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:site:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:site:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '地点修改', m.`menu_id`, 20, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:site:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:site:edit')
LIMIT 1;
