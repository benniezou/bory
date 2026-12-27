-- ============================================================================
-- 20261223_scm_08_supplier_supply_seed.sql
-- BORY SCM G08 供应商物料及供货资格域初始化数据
--   1) sys_number_rule 编码规则
--      - SCM_SUPPLIER_MATERIAL（5 片段，前缀 SCM-SM）
--      - SCM_SUPPLIER_SUPPLY_APPLY（5 片段，前缀 SCM-SA）
--      - SCM_SUPPLIER_SUPPLY_QUALIFICATION（5 片段，前缀 SCM-SQ）
--   2) sys_menu 供应商物料及供货资格权限按钮（17 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN
--     (202612231100000011, 202612231100000012, 202612231100000013);
--   DELETE FROM sys_number_rule WHERE id IN
--     (202612231100000011, 202612231100000012, 202612231100000013);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu
--     WHERE perms LIKE 'supplier:material:%' OR perms LIKE 'supplier:supply:%');
--   DELETE FROM sys_menu WHERE perms IN (
--     'supplier:material:list','supplier:material:query',
--     'supplier:material:add','supplier:material:edit',
--     'supplier:material:activate','supplier:material:suspend',
--     'supplier:material:terminate',
--     'supplier:supply:list','supplier:supply:query',
--     'supplier:supply:apply:list','supplier:supply:apply:query',
--     'supplier:supply:apply:add','supplier:supply:apply:edit',
--     'supplier:supply:apply:submit','supplier:supply:apply:cancel',
--     'supplier:supply:review','supplier:supply:apply');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则 ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000011, 'SCM_SUPPLIER_MATERIAL', 'SCM供应商物料合作编码', 'SCM_SUPPLIER_MATERIAL', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SM+yyyyMM+6位月流水（如 SCM-SM-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_MATERIAL');

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000012, 'SCM_SUPPLIER_SUPPLY_APPLY', 'SCM供货资格申请编码', 'SCM_SUPPLIER_SUPPLY_APPLY', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SA+yyyyMM+6位月流水（如 SCM-SA-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_SUPPLY_APPLY');

INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000013, 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 'SCM供货资格编码', 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-SQ+yyyyMM+6位月流水（如 SCM-SQ-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_SUPPLY_QUALIFICATION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100001101 AS id, 'SCM_SUPPLIER_MATERIAL' AS rule_code, 'prefix' AS segment_code, '物料合作编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-SM' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-SM' AS remark
    UNION ALL SELECT 202612231100001102, 'SCM_SUPPLIER_MATERIAL', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100001103, 'SCM_SUPPLIER_MATERIAL', 'date', '物料合作编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100001104, 'SCM_SUPPLIER_MATERIAL', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100001105, 'SCM_SUPPLIER_MATERIAL', 'seq', '物料合作编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
    UNION ALL SELECT 202612231100001201, 'SCM_SUPPLIER_SUPPLY_APPLY', 'prefix', '供货资格申请编码前缀', 'FIXED', 'SCM-SA', NULL, 1, '固定前缀 SCM-SA'
    UNION ALL SELECT 202612231100001202, 'SCM_SUPPLIER_SUPPLY_APPLY', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100001203, 'SCM_SUPPLIER_SUPPLY_APPLY', 'date', '供货资格申请编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100001204, 'SCM_SUPPLIER_SUPPLY_APPLY', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100001205, 'SCM_SUPPLIER_SUPPLY_APPLY', 'seq', '供货资格申请编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
    UNION ALL SELECT 202612231100001301, 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 'prefix', '供货资格编码前缀', 'FIXED', 'SCM-SQ', NULL, 1, '固定前缀 SCM-SQ'
    UNION ALL SELECT 202612231100001302, 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100001303, 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 'date', '供货资格编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100001304, 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100001305, 'SCM_SUPPLIER_SUPPLY_QUALIFICATION', 'seq', '供货资格编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 供应商物料合作权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作列表', m.`menu_id`, 85, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作查询', m.`menu_id`, 86, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作新增', m.`menu_id`, 87, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作修改', m.`menu_id`, 88, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作启用', m.`menu_id`, 89, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:activate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:activate')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作暂停', m.`menu_id`, 90, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:suspend', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:suspend')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供应商物料合作终止', m.`menu_id`, 91, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:material:terminate', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:material:terminate')
LIMIT 1;

-- ---------- 3) 供货资格权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格列表', m.`menu_id`, 92, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格查询', m.`menu_id`, 93, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请列表', m.`menu_id`, 94, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请查询', m.`menu_id`, 95, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请新增', m.`menu_id`, 96, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请修改', m.`menu_id`, 97, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请提交', m.`menu_id`, 98, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请取消', m.`menu_id`, 99, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格申请审核', m.`menu_id`, 100, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '供货资格生效', m.`menu_id`, 101, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:supply:apply', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:supply:apply')
LIMIT 1;
