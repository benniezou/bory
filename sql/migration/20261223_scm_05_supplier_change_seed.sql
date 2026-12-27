-- ============================================================================
-- 20261223_scm_05_supplier_change_seed.sql
-- BORY SCM G05 供应商档案变更域初始化数据
--   1) sys_number_rule 编码规则 SCM_SUPPLIER_CHANGE（5 片段）
--   2) sys_menu 供应商变更申请权限按钮（9 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id = 202612231100000007;
--   DELETE FROM sys_number_rule WHERE id = 202612231100000007;
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms IN (
--     'supplier:change:list','supplier:change:query','supplier:change:add','supplier:change:edit',
--     'supplier:change:submit','supplier:change:cancel','supplier:change:review','supplier:change:apply',
--     'supplier:change:review:high-risk'));
--   DELETE FROM sys_menu WHERE perms IN (
--     'supplier:change:list','supplier:change:query','supplier:change:add','supplier:change:edit',
--     'supplier:change:submit','supplier:change:cancel','supplier:change:review','supplier:change:apply',
--     'supplier:change:review:high-risk');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则：SCM_SUPPLIER_CHANGE ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000007, 'SCM_SUPPLIER_CHANGE', 'SCM供应商档案变更编号', 'SCM_SUPPLIER_CHANGE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-CHG+yyyyMM+6位月流水（如 SCM-CHG-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_CHANGE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000701 AS id, 'SCM_SUPPLIER_CHANGE' AS rule_code, 'prefix' AS segment_code, '变更申请编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-CHG' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-CHG' AS remark
    UNION ALL SELECT 202612231100000702, 'SCM_SUPPLIER_CHANGE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000703, 'SCM_SUPPLIER_CHANGE', 'date', '变更申请编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000704, 'SCM_SUPPLIER_CHANGE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000705, 'SCM_SUPPLIER_CHANGE', 'seq', '变更申请编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 变更申请权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请列表', m.`menu_id`, 47, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请查询', m.`menu_id`, 48, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请新增', m.`menu_id`, 49, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请修改', m.`menu_id`, 50, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请提交', m.`menu_id`, 51, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请取消', m.`menu_id`, 52, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请审核', m.`menu_id`, 53, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '变更申请应用', m.`menu_id`, 54, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:apply', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:apply')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '高风险变更审核', m.`menu_id`, 55, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:change:review:high-risk', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:change:review:high-risk')
LIMIT 1;
