-- ============================================================================
-- 20261223_scm_07_supplier_qualification_seed.sql
-- BORY SCM G07 供应商资质管理域初始化数据
--   1) sys_number_rule 编码规则 SCM_SUPPLIER_QUALIFICATION（5 片段）
--   2) sys_menu 供应商资质权限按钮（19 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id = 202612231100000010;
--   DELETE FROM sys_number_rule WHERE id = 202612231100000010;
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms LIKE 'supplier:qualification:%');
--   DELETE FROM sys_menu WHERE perms IN (
--     'supplier:qualification:type:list','supplier:qualification:type:query',
--     'supplier:qualification:type:add','supplier:qualification:type:edit',
--     'supplier:qualification:type:enable','supplier:qualification:type:disable',
--     'supplier:qualification:rule:list','supplier:qualification:rule:query',
--     'supplier:qualification:rule:add','supplier:qualification:rule:edit',
--     'supplier:qualification:rule:enable','supplier:qualification:rule:disable',
--     'supplier:qualification:list','supplier:qualification:query',
--     'supplier:qualification:add','supplier:qualification:edit',
--     'supplier:qualification:submit','supplier:qualification:review',
--     'supplier:qualification:apply');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则：SCM_SUPPLIER_QUALIFICATION ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000010, 'SCM_SUPPLIER_QUALIFICATION', 'SCM供应商资质档案编码', 'SCM_SUPPLIER_QUALIFICATION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-QL+yyyyMM+6位月流水（如 SCM-QL-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_QUALIFICATION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100001001 AS id, 'SCM_SUPPLIER_QUALIFICATION' AS rule_code, 'prefix' AS segment_code, '资质档案编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-QL' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-QL' AS remark
    UNION ALL SELECT 202612231100001002, 'SCM_SUPPLIER_QUALIFICATION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100001003, 'SCM_SUPPLIER_QUALIFICATION', 'date', '资质档案编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100001004, 'SCM_SUPPLIER_QUALIFICATION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100001005, 'SCM_SUPPLIER_QUALIFICATION', 'seq', '资质档案编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 资质权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质类型列表', m.`menu_id`, 66, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:type:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:type:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质类型查询', m.`menu_id`, 67, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:type:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:type:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质类型新增', m.`menu_id`, 68, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:type:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:type:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质类型修改', m.`menu_id`, 69, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:type:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:type:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质类型启用', m.`menu_id`, 70, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:type:enable', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:type:enable')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质类型停用', m.`menu_id`, 71, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:type:disable', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:type:disable')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质规则列表', m.`menu_id`, 72, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:rule:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:rule:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质规则查询', m.`menu_id`, 73, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:rule:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:rule:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质规则新增', m.`menu_id`, 74, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:rule:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:rule:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质规则修改', m.`menu_id`, 75, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:rule:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:rule:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质规则启用', m.`menu_id`, 76, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:rule:enable', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:rule:enable')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '资质规则停用', m.`menu_id`, 77, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:rule:disable', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:rule:disable')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质列表', m.`menu_id`, 78, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质查询', m.`menu_id`, 79, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质新增', m.`menu_id`, 80, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质修改', m.`menu_id`, 81, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质提交', m.`menu_id`, 82, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质审核', m.`menu_id`, 83, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商资质生效', m.`menu_id`, 84, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:qualification:apply', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:qualification:apply')
LIMIT 1;
