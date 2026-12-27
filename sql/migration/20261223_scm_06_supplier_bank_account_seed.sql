-- ============================================================================
-- 20261223_scm_06_supplier_bank_account_seed.sql
-- BORY SCM G06 供应商银行账户域初始化数据
--   1) sys_number_rule 编码规则 SCM_SUPPLIER_BANK_ACCOUNT（5 片段）
--   2) sys_number_rule 编码规则 SCM_SUPPLIER_BANK_CHANGE（5 片段）
--   3) sys_menu 供应商银行账户权限按钮（10 项，默认不写 sys_role_menu）
--
-- 幂等：按固定主键 / 业务唯一键判存在，重复执行不产生重复行
-- 回滚（确认无业务引用后手工执行）：
--   DELETE FROM sys_number_rule_segment WHERE rule_id IN (202612231100000008, 202612231100000009);
--   DELETE FROM sys_number_rule WHERE id IN (202612231100000008, 202612231100000009);
--   DELETE FROM sys_role_menu WHERE menu_id IN (SELECT menu_id FROM sys_menu WHERE perms IN (
--     'supplier:bank:account:list','supplier:bank:account:query',
--     'supplier:bank:change:list','supplier:bank:change:query','supplier:bank:change:add',
--     'supplier:bank:change:edit','supplier:bank:change:submit','supplier:bank:change:cancel',
--     'supplier:bank:change:review','supplier:bank:change:apply'));
--   DELETE FROM sys_menu WHERE perms IN (
--     'supplier:bank:account:list','supplier:bank:account:query',
--     'supplier:bank:change:list','supplier:bank:change:query','supplier:bank:change:add',
--     'supplier:bank:change:edit','supplier:bank:change:submit','supplier:bank:change:cancel',
--     'supplier:bank:change:review','supplier:bank:change:apply');
-- ============================================================================
SET NAMES utf8mb4;

-- ---------- 1) 业务编码规则：SCM_SUPPLIER_BANK_CHANGE ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000008, 'SCM_SUPPLIER_BANK_CHANGE', 'SCM供应商银行账户变更编号', 'SCM_SUPPLIER_BANK_CHANGE', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-BNK+yyyyMM+6位月流水（如 SCM-BNK-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_BANK_CHANGE');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000801 AS id, 'SCM_SUPPLIER_BANK_CHANGE' AS rule_code, 'prefix' AS segment_code, '银行变更编号前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-BNK' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-BNK' AS remark
    UNION ALL SELECT 202612231100000802, 'SCM_SUPPLIER_BANK_CHANGE', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000803, 'SCM_SUPPLIER_BANK_CHANGE', 'date', '银行变更编号日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000804, 'SCM_SUPPLIER_BANK_CHANGE', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000805, 'SCM_SUPPLIER_BANK_CHANGE', 'seq', '银行变更编号月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 2) 业务编码规则：SCM_SUPPLIER_BANK_ACCOUNT ----------
INSERT INTO sys_number_rule
    (id, rule_code, rule_name, business_type, version, priority, condition_config,
     reset_type, sequence_scope, scope_fields, sequence_start, sequence_step, sequence_length,
     sequence_max, overflow_policy, effective_time, expire_time, status, remark,
     create_by, create_time, update_by, update_time, del_flag)
SELECT 202612231100000009, 'SCM_SUPPLIER_BANK_ACCOUNT', 'SCM供应商银行账户编码', 'SCM_SUPPLIER_BANK_ACCOUNT', 1, 100, NULL,
       'MONTHLY', 'GLOBAL', NULL, 1, 1, 6,
       NULL, 'EXPAND', NULL, NULL, 1, 'SCM-BA+yyyyMM+6位月流水（如 SCM-BA-202612-000001），后端生成不可修改',
       'admin', NOW(3), 'admin', NOW(3), '0'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule r WHERE r.rule_code = 'SCM_SUPPLIER_BANK_ACCOUNT');

INSERT INTO sys_number_rule_segment
    (id, rule_id, segment_code, segment_name, segment_type, segment_value,
     format_pattern, segment_order, enabled, remark, create_time)
SELECT x.id, r.id, x.segment_code, x.segment_name, x.segment_type, x.segment_value,
       x.format_pattern, x.segment_order, 1, x.remark, NOW(3)
FROM (
    SELECT 202612231100000901 AS id, 'SCM_SUPPLIER_BANK_ACCOUNT' AS rule_code, 'prefix' AS segment_code, '银行账户编码前缀' AS segment_name,
           'FIXED' AS segment_type, 'SCM-BA' AS segment_value,
           NULL AS format_pattern, 1 AS segment_order, '固定前缀 SCM-BA' AS remark
    UNION ALL SELECT 202612231100000902, 'SCM_SUPPLIER_BANK_ACCOUNT', 'sep1', '分隔符', 'SEPARATOR', '-', NULL, 2, '分隔符 -'
    UNION ALL SELECT 202612231100000903, 'SCM_SUPPLIER_BANK_ACCOUNT', 'date', '银行账户编码日期', 'DATE', NULL, 'yyyyMM', 3, '日期 yyyyMM'
    UNION ALL SELECT 202612231100000904, 'SCM_SUPPLIER_BANK_ACCOUNT', 'sep2', '分隔符', 'SEPARATOR', '-', NULL, 4, '分隔符 -'
    UNION ALL SELECT 202612231100000905, 'SCM_SUPPLIER_BANK_ACCOUNT', 'seq', '银行账户编码月流水', 'SEQUENCE', NULL, NULL, 5, '6 位月流水'
) x
JOIN sys_number_rule r ON r.rule_code = x.rule_code
WHERE NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.id = x.id)
  AND NOT EXISTS (SELECT 1 FROM sys_number_rule_segment s WHERE s.rule_id = r.id AND s.segment_code = x.segment_code);

-- ---------- 3) 银行账户权限按钮 ----------
INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户列表', m.`menu_id`, 56, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:account:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:account:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户查询', m.`menu_id`, 57, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:account:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:account:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更列表', m.`menu_id`, 58, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:list', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:list')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更查询', m.`menu_id`, 59, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:query', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:query')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更新增', m.`menu_id`, 60, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:add', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:add')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更修改', m.`menu_id`, 61, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:edit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:edit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更提交', m.`menu_id`, 62, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:submit', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:submit')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更取消', m.`menu_id`, 63, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:cancel', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:cancel')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更审核', m.`menu_id`, 64, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:review', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:review')
LIMIT 1;

INSERT INTO `sys_menu` (`menu_name`,`parent_id`,`order_num`,`path`,`component`,`query`,`route_name`,`is_frame`,`is_cache`,`menu_type`,`visible`,`status`,`perms`,`icon`,`create_by`,`create_time`)
SELECT '银行账户变更应用', m.`menu_id`, 65, '', NULL, NULL, '', 1, 0, 'F', '0', '0', 'supplier:bank:change:apply', '#', 'admin', NOW()
FROM `sys_menu` m
WHERE m.`perms` = 'supplier:info:list' AND m.`menu_type` = 'C'
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` x WHERE x.`perms` = 'supplier:bank:change:apply')
LIMIT 1;
