-- ============================================================================
-- 20261223_scm_04_supplier_admission_seed.sql
-- BORY SCM G04 供应商准入域初始化数据
--   1) sys_number_rule 编码规则 SCM_ADMISSION（5 片段）
--   2) sys_menu 准入申请/准入规则权限按钮（14 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id = 202612231100000006;
--   DELETE FROM sys_number_rule WHERE id = 202612231100000006;
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms IN (
--     'supplier:admission:list','supplier:admission:query','supplier:admission:add','supplier:admission:edit',
--     'supplier:admission:submit','supplier:admission:withdraw','supplier:admission:cancel','supplier:admission:review',
--     'supplier:admission:rule:list','supplier:admission:rule:query','supplier:admission:rule:add',
--     'supplier:admission:rule:edit','supplier:admission:rule:enable','supplier:admission:rule:disable'));
--   DELETE FROM sys_menu WHERE perms IN (
--     'supplier:admission:list','supplier:admission:query','supplier:admission:add','supplier:admission:edit',
--     'supplier:admission:submit','supplier:admission:withdraw','supplier:admission:cancel','supplier:admission:review',
--     'supplier:admission:rule:list','supplier:admission:rule:query','supplier:admission:rule:add',
--     'supplier:admission:rule:edit','supplier:admission:rule:enable','supplier:admission:rule:disable');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则：SCM_ADMISSION ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000006, 'SCM_ADMISSION', 'SCM供应商准入申请编码', 'SCM_ADMISSION', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-AD+yyyyMM+6位月流水（如 SCM-AD-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_ADMISSION');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000601 AS id, 'SCM_ADMISSION' AS rule_code, 'prefix' AS segment_code, '准入申请编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-AD' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-AD' AS remark
    UNION ALL SELECT 202612231100000602, 'SCM_ADMISSION', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000603, 'SCM_ADMISSION', 'date', '准入申请编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000604, 'SCM_ADMISSION', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000605, 'SCM_ADMISSION', 'seq', '准入申请编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 准入申请权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请列表', m.`menu_id`, 33, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请查询', m.`menu_id`, 34, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请新增', m.`menu_id`, 35, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请修改', m.`menu_id`, 36, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请提交', m.`menu_id`, 37, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请撤回', m.`menu_id`, 38, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:withdraw', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:withdraw')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请取消', m.`menu_id`, 39, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入申请审核', m.`menu_id`, 40, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:review')
LIMIT 1;

-- ---------- 3) 准入规则权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入规则列表', m.`menu_id`, 41, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:rule:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:rule:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入规则查询', m.`menu_id`, 42, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:rule:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:rule:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入规则新增', m.`menu_id`, 43, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:rule:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:rule:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入规则修改', m.`menu_id`, 44, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:rule:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:rule:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入规则启用', m.`menu_id`, 45, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:rule:enable', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:rule:enable')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '准入规则停用', m.`menu_id`, 46, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:admission:rule:disable', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:admission:rule:disable')
LIMIT 1;

